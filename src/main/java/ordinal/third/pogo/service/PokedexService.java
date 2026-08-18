package ordinal.third.pogo.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import ordinal.third.pogo.mapper.CalcyDexMoveSetMapper;
import ordinal.third.pogo.mapper.PokedexJsonMapper;
import ordinal.third.pogo.mapper.PokemonSpeciesCsvMapper;
import ordinal.third.pogo.vo.CalcyDexMoveSetVO;
import ordinal.third.pogo.vo.PokedexJsonVO;
import ordinal.third.pogo.vo.PokemonSpeciesCsvVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

@Service
@RequiredArgsConstructor
public class PokedexService {

    private final PokedexJsonMapper pokedexJsonMapper;
    private final PokemonSpeciesCsvMapper pokemonSpeciesCsvMapper;
    private final CalcyDexMoveSetMapper calcyDexMoveSetMapper;
    private final CalcyDexMoveSetCalculator calcyDexMoveSetCalculator;
    private final CalcyDexPokemonClient calcyDexPokemonClient;
    private final DataSource dataSource;
    private final ReentrantLock lock = new ReentrantLock();

    private static final String LOCAL_PATH = "src/main/resources/pokedex.json";
    private static final String REMOTE_URL = "https://pokemon-go-api.github.io/pokemon-go-api/api/pokedex.json";
    private static final String GENDER_RATIO_LOCAL_PATH = "src/main/resources/pokemon_species.csv";
    private static final String GENDER_RATIO_REMOTE_URL = "https://raw.githubusercontent.com/PokeAPI/pokeapi/master/data/v2/csv/pokemon_species.csv";
    private static final String STEP4_SCRIPT_PATH = "sql/Script-4.sql";
    private static final int MOVE_SET_BATCH_SIZE = 500;

    @Transactional
    public Map<String, Object> downloadPokedexJson() {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            File localFile = new File(LOCAL_PATH);
            long localSize = localFile.exists() ? localFile.length() : -1;
            boolean downloadTriggered = false;
            details.add("로컬 파일 확인: " + (localFile.exists() ? "존재함 (" + localSize + " bytes)" : "존재하지 않음"));

            // 원격 파일 정보 확인 (HEAD 요청)
            URL url = new URL(REMOTE_URL);
            details.add("원격 서버 연결 시도 중 (" + REMOTE_URL + ")...");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("HEAD");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            int responseCode = connection.getResponseCode();
            
            if (responseCode != HttpURLConnection.HTTP_OK) {
                connection.disconnect();
                details.add("원격 서버 연결 실패 (HTTP " + responseCode + "). 로컬 파일을 강제 사용합니다.");
            } else {
                long remoteSize = connection.getContentLengthLong();
                details.add("원격 파일 확인 완료: " + remoteSize + " bytes");
                connection.disconnect();

                // 크기가 동일한 경우 최신 파일로 간주
                if (localSize == remoteSize && localSize > 0) {
                    details.add("로컬 파일과 원격 파일의 크기가 동일합니다. 다운로드를 건너뜁니다.");
                } else {
                    // 파일 크기가 다르거나 로컬 파일이 없는 경우 최신 버전 다운로드 진행
                    details.add("최신 버전 다운로드 시작...");
                    HttpURLConnection downloadConn = (HttpURLConnection) url.openConnection();
                    downloadConn.setRequestMethod("GET");
                    downloadConn.setConnectTimeout(10000);
                    downloadConn.setReadTimeout(15000);
                    
                    if (downloadConn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                        // 안전하게 임시 파일에 먼저 다운로드
                        File tempFile = new File(localFile.getParentFile(), "pokedex.json.tmp");
                        details.add("임시 다운로드 파일 생성: " + tempFile.getAbsolutePath());
                        try (InputStream in = downloadConn.getInputStream()) {
                            Files.copy(in, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        }
                        downloadConn.disconnect();
                        
                        if (tempFile.exists() && tempFile.length() > 0) {
                            // 다운로드 완료 후 기존 pokedex.json 파일 교체
                            Files.move(tempFile.toPath(), localFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                            details.add("임시 파일을 공식 pokedex.json 파일로 교체 완료했습니다.");
                            downloadTriggered = true;
                        } else {
                            if (tempFile.exists()) tempFile.delete();
                            details.add("오류: 다운로드된 임시 파일 크기가 0입니다. 기존 로컬 파일을 사용합니다.");
                        }
                    } else {
                        downloadConn.disconnect();
                        details.add("오류: 원격 파일 다운로드 실패. 기존 로컬 파일을 사용합니다.");
                    }
                }
            }

            // 1. pokedex.json 파싱 및 pokedex_json 적재 시작
            details.add("pokedex.json 파싱 및 pokedex_json 테이블 적재를 시작합니다...");
            File file = new File(LOCAL_PATH);
            if (!file.exists()) {
                details.add("오류: 로컬 pokedex.json 파일이 존재하지 않습니다.");
                return Map.of("ok", false, "message", "로컬 pokedex.json 파일이 존재하지 않습니다.", "details", details);
            }

            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            
            JsonNode rootNode = mapper.readTree(file);
            if (!rootNode.isArray()) {
                details.add("오류: pokedex.json 파일 형식이 배열이 아닙니다.");
                return Map.of("ok", false, "message", "pokedex.json 파일의 형식이 올바르지 않습니다. (배열이 아님)", "details", details);
            }
            details.add("JSON 파싱 및 메모리 로드 완료. 포켓몬 변환 시작...");

            List<PokedexJsonVO> listToInsert = new ArrayList<>();
            int baseCount = 0;
            int formCount = 0;

            for (JsonNode node : rootNode) {
                // 최상위 객체에 대한 파싱 (dexFormNr = 1)
                PokedexJsonVO baseVo = parsePokemonNode(node, 1);
                if (baseVo != null) {
                    listToInsert.add(baseVo);
                    baseCount++;
                }

                // regionForms 객체의 요소에 대한 파싱 (dexFormNr = 0)
                JsonNode regionFormsNode = node.get("regionForms");
                if (regionFormsNode != null && regionFormsNode.isObject()) {
                    Iterator<Map.Entry<String, JsonNode>> fields = regionFormsNode.fields();
                    while (fields.hasNext()) {
                        Map.Entry<String, JsonNode> entry = fields.next();
                        JsonNode formNode = entry.getValue();
                        PokedexJsonVO formVo = parsePokemonNode(formNode, 0);
                        if (formVo != null) {
                            listToInsert.add(formVo);
                            formCount++;
                        }
                    }
                }
            }
            details.add(String.format("포켓몬 기본형(base) %d건 파싱 완료", baseCount));
            details.add(String.format("지역 폼(regionForms) %d건 파싱 완료", formCount));
            // pokedex.json assetForms를 파싱하여 암컷 이미지(image_g2) 매핑
            int femaleMapCount = 0;
            for (JsonNode node : rootNode) {
                JsonNode assetFormsNode = node.get("assetForms");
                if (assetFormsNode != null && assetFormsNode.isArray()) {
                    for (JsonNode assetForm : assetFormsNode) {
                        JsonNode isFemaleNode = assetForm.get("isFemale");
                        JsonNode formNode = assetForm.get("form");
                        boolean isFemale = (isFemaleNode != null && isFemaleNode.asBoolean())
                                || (formNode != null && "FEMALE".equals(formNode.asText()));
                        if (isFemale) {
                            JsonNode imageNode = assetForm.get("image");
                            if (imageNode != null && !imageNode.isNull()) {
                                String originalImage = imageNode.asText();
                                String cleanImage = originalImage.replace(".g2", "").replace(".fFEMALE", "");
                                for (PokedexJsonVO vo : listToInsert) {
                                    if (cleanImage.equals(vo.getImage())) {
                                        vo.setImageG2(originalImage);
                                        femaleMapCount++;
                                    }
                                }
                            }
                        }
                    }
                }
            }
            details.add(String.format("암컷 이미지(image_g2) 매핑 완료: %d건", femaleMapCount));
            // pokedex_json 테이블의 기존 데이터를 다 지워줘.
            details.add("pokedex_json 테이블의 기존 데이터를 비우는 중...");
            pokedexJsonMapper.deleteAll();
            details.add("pokedex_json 기존 데이터 삭제 완료");

            // pokedex_json 테이블에 데이터 삽입 (500개씩 벌크 분할 실행)
            int totalInserted = 0;
            int batchSize = 500;
            for (int i = 0; i < listToInsert.size(); i += batchSize) {
                List<PokedexJsonVO> subList = listToInsert.subList(i, Math.min(i + batchSize, listToInsert.size()));
                pokedexJsonMapper.insertBatch(subList);
                totalInserted += subList.size();
                details.add(String.format("데이터 삽입 진행 중... (%d/%d건)", totalInserted, listToInsert.size()));
            }

            details.add(String.format("최종 DB 적재 완료: 총 %d건", totalInserted));
            return Map.of("ok", true, "insertedCount", totalInserted, "status", downloadTriggered ? "UPDATED" : "LATEST", "details", details);
        } catch (Exception e) {
            details.add("예외 발생: " + e.getMessage());
            return Map.of("ok", false, "message", "오류 발생: " + e.getMessage(), "details", details);
        } finally {
            lock.unlock();
        }
    }

    private PokedexJsonVO parsePokemonNode(JsonNode node, int dexFormNr) {
        if (node == null || node.isNull()) {
            return null;
        }

        PokedexJsonVO vo = new PokedexJsonVO();
        vo.setDexFormNr(dexFormNr);
        
        // id
        String id = node.path("id").asText("");
        if (id.isEmpty()) {
            throw new IllegalArgumentException("포켓몬 노드에 'id' 필드가 존재하지 않거나 비어 있습니다.");
        }
        vo.setId(id);

        // formId
        String formId = node.path("formId").asText("");
        if (formId.isEmpty()) {
            throw new IllegalArgumentException("포켓몬 노드에 'formId' 필드가 존재하지 않거나 비어 있습니다.");
        }
        vo.setFormId(formId);

        // dexNr
        int dexNr = node.path("dexNr").asInt(-1);
        if (dexNr < 0) {
            throw new IllegalArgumentException("포켓몬 노드(ID: " + id + ")에 'dexNr' 필드가 존재하지 않거나 음수입니다.");
        }
        vo.setDexNr(dexNr);
        
        // names - Korean
        String koreanName = node.path("names").path("Korean").asText("");
        if (koreanName.isEmpty()) {
            throw new IllegalArgumentException("포켓몬 노드(ID: " + id + ")에 한국어 이름(names.Korean)이 누락되었습니다.");
        }
        vo.setKorean(koreanName);
        
        // stats - attack, defense, stamina
        JsonNode statsNode = node.path("stats");
        if (statsNode.isMissingNode() || statsNode.isNull()) {
            throw new IllegalArgumentException("포켓몬 노드(ID: " + id + ")에 'stats' 정보가 없습니다.");
        }
        
        int attack = statsNode.path("attack").asInt(-1);
        int defense = statsNode.path("defense").asInt(-1);
        int stamina = statsNode.path("stamina").asInt(-1);
        
        if (attack < 0 || defense < 0 || stamina < 0) {
            throw new IllegalArgumentException("포켓몬 노드(ID: " + id + ")의 공격/방어/체력 스탯 값이 올바르지 않습니다.");
        }
        
        vo.setAttack(attack);
        vo.setDefense(defense);
        vo.setStamina(stamina);
        
        // pokemonClass
        JsonNode pokemonClassNode = node.get("pokemonClass");
        if (pokemonClassNode != null && !pokemonClassNode.isNull()) {
            vo.setPokemonClass(pokemonClassNode.asText());
        } else {
            vo.setPokemonClass(null);
        }
        
        // assets - image
        JsonNode imageNode = node.path("assets").path("image");
        if (!imageNode.isMissingNode() && !imageNode.isNull()) {
            vo.setImage(imageNode.asText());
        } else {
            vo.setImage(null);
        }
        
        return vo;
    }

    @Transactional
    public Map<String, Object> processPokedexStep1_5() throws Exception {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            details.add("pokedex_json 테이블에서 전체 포켓몬 정보 조회 중...");
            List<PokedexJsonVO> list = pokedexJsonMapper.selectAll();
            if (list == null || list.isEmpty()) {
                details.add("오류: 데이터가 존재하지 않습니다.");
                return Map.of("ok", false, "message", "데이터가 존재하지 않습니다. 1단계를 먼저 실행해 주세요.", "details", details);
            }
            details.add(String.format("조회 완료: 총 %d건", list.size()));

            // 2. 지가르데(Zygarde) 스탯 보정
            PokedexJsonVO zygardeTen = null;
            PokedexJsonVO zygarde = null;
            for (PokedexJsonVO vo : list) {
                if ("ZYGARDE_TEN_PERCENT".equals(vo.getFormId())) {
                    zygardeTen = vo;
                } else if ("ZYGARDE".equals(vo.getFormId())) {
                    zygarde = vo;
                }
            }
            if (zygardeTen == null) {
                throw new IllegalStateException("지가르데 10% 폼(ZYGARDE_TEN_PERCENT) 데이터를 찾을 수 없습니다.");
            }
            if (zygarde == null) {
                throw new IllegalStateException("지가르데 기본 폼(ZYGARDE) 데이터를 찾을 수 없습니다.");
            }
            zygarde.setAttack(zygardeTen.getAttack());
            zygarde.setDefense(zygardeTen.getDefense());
            zygarde.setStamina(zygardeTen.getStamina());
            details.add("지가르데(Zygarde) 스탯 보정 처리 완료 (10% 폼 스탯 복사)");

            // 3. Level 50 최대 CP 계산
            details.add("Level 50 최대 CP 계산 시작...");
            double cpmSq = 0.7061041295689163;
            for (PokedexJsonVO vo : list) {
                if (vo.getAttack() == null || vo.getDefense() == null || vo.getStamina() == null) {
                    throw new IllegalStateException("포켓몬(이름: " + vo.getKorean() + ", ID: " + vo.getId() + ")의 스탯(attack, defense, stamina) 정보가 누락되었습니다.");
                }
                double atk = vo.getAttack() + 15;
                double def = vo.getDefense() + 15;
                double sta = vo.getStamina() + 15;
                
                int maxCp = (int) Math.max(10, Math.floor(atk * Math.sqrt(def) * Math.sqrt(sta) * cpmSq / 10.0));
                vo.setMaxCp(maxCp);
            }
            details.add("최대 CP 계산 완료");

            // 4. Update DB
            details.add("데이터베이스 업데이트(pokedex_json) 진행 중...");
            for (PokedexJsonVO vo : list) {
                pokedexJsonMapper.updateEvolutionAndCp(vo);
            }
            details.add("데이터베이스 업데이트 완료");

            return Map.of("ok", true, "updatedCount", list.size(), "status", "SUCCESS", "details", details);
        } finally {
            lock.unlock();
        }
    }

    @Transactional
    public Map<String, Object> importPokedexStep3() throws Exception {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            details.add("pokedex_json 데이터 전체 조회 중...");
            List<PokedexJsonVO> list = pokedexJsonMapper.selectAll();
            if (list == null || list.isEmpty()) {
                details.add("오류: pokedex_json 데이터가 존재하지 않습니다.");
                return Map.of("ok", false, "message", "pokedex_json 데이터가 존재하지 않습니다. 1단계를 먼저 실행해 주세요.", "details", details);
            }
            details.add(String.format("조회 성공: 총 %d건", list.size()));

            // Filter for dexFormNr = 1
            List<PokedexJsonVO> baseList = new ArrayList<>();
            for (PokedexJsonVO vo : list) {
                if (vo.getDexFormNr() != null && vo.getDexFormNr() == 1) {
                    baseList.add(vo);
                }
            }
            details.add(String.format("기본형(dexFormNr = 1) 필터링 완료: %d건", baseList.size()));

            // Sort: maxCp DESC, dexNr DESC
            details.add("최대 CP 내림차순 및 도감 번호 내림차순 기준 정렬 시작...");
            baseList.sort((a, b) -> {
                int maxCpA = a.getMaxCp();
                int maxCpB = b.getMaxCp();
                if (maxCpA != maxCpB) {
                    return Integer.compare(maxCpB, maxCpA);
                }
                int dexNrA = a.getDexNr();
                int dexNrB = b.getDexNr();
                return Integer.compare(dexNrB, dexNrA);
            });
            details.add("정렬 완료 및 랭킹 부여 시작");

            // Upsert each record into pokedex table
            details.add("pokedex 테이블 Upsert(동기화) 진행 중...");
            int upsertedCount = 0;
            for (int i = 0; i < baseList.size(); i++) {
                PokedexJsonVO vo = baseList.get(i);
                Integer no = vo.getDexNr();
                String name = vo.getKorean();
                String dv = mapPokemonClassToDv(vo.getPokemonClass());
                Integer rankNo = i + 1;

                pokedexJsonMapper.upsertPokedex(no, name, dv, rankNo);
                upsertedCount++;
                
                if (upsertedCount % 100 == 0 || upsertedCount == baseList.size()) {
                    details.add(String.format("Upsert 완료 (%d/%d건)...", upsertedCount, baseList.size()));
                }
            }

            return Map.of("ok", true, "upsertedCount", upsertedCount, "status", "SUCCESS", "details", details);
        } finally {
            lock.unlock();
        }
    }

    @Transactional
    public Map<String, Object> processPokedexStep3_5() throws Exception {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            details.add("pokemon_species_csv 테이블에서 데이터 조회 중...");
            List<PokemonSpeciesCsvVO> speciesList = pokemonSpeciesCsvMapper.selectAll();
            if (speciesList == null || speciesList.isEmpty()) {
                details.add("오류: pokemon_species_csv 테이블에 데이터가 없습니다. 스텝 2를 먼저 진행해 주세요.");
                return Map.of("ok", false, "message", "데이터가 존재하지 않습니다. 스텝 2를 먼저 실행해 주세요.", "details", details);
            }
            details.add(String.format("데이터 조회 성공: %d건", speciesList.size()));

            // Update database pokedex table for each species entry
            details.add("pokedex 테이블에 base_no, evl, 성비(GNDR_RT) 컬럼 업데이트 진행 중...");
            int updatedCount = 0;
            for (PokemonSpeciesCsvVO vo : speciesList) {
                if (vo.getId() == null) {
                    throw new IllegalStateException("pokemon_species_csv 테이블의 데이터에 ID가 누락되었습니다.");
                }
                if (vo.getBaseNo() == null) {
                    throw new IllegalStateException("포켓몬 ID " + vo.getId() + "의 base_no 데이터가 누락되었습니다. 스텝 2.5를 먼저 실행해 주세요.");
                }
                if (vo.getEvl() == null) {
                    throw new IllegalStateException("포켓몬 ID " + vo.getId() + "의 evl 데이터가 누락되었습니다. 스텝 2.5를 먼저 실행해 주세요.");
                }
                if (vo.getGenderRate() == null) {
                    throw new IllegalStateException("포켓몬 ID " + vo.getId() + "의 gender_rate 데이터가 누락되었습니다.");
                }
                String matchedCode = mapGenderRateToCode(vo.getGenderRate());
                
                pokedexJsonMapper.updatePokedexStep3_5(vo.getId(), vo.getBaseNo(), vo.getEvl(), matchedCode);
                updatedCount++;
            }
            details.add(String.format("베이스 정보 및 성비 업데이트 완료: 총 %d건", updatedCount));

            return Map.of("ok", true, "updatedCount", updatedCount, "status", "SUCCESS", "details", details);
        } finally {
            lock.unlock();
        }
    }

    @Transactional
    public Map<String, Object> processPokedexStep4() {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            details.add("Script-4.sql 실행 시작...");

            ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
            populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
            populator.addScript(new ClassPathResource(STEP4_SCRIPT_PATH));
            DatabasePopulatorUtils.execute(populator, dataSource);

            details.add("Script-4.sql 실행 완료");
            return Map.of("ok", true, "status", "SUCCESS", "details", details);
        } finally {
            lock.unlock();
        }
    }

    @Transactional
    public Map<String, Object> processCalcyDexMoveSets() throws Exception {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            details.add("pokedex 테이블에서 rank_ 1~205 대상 조회 중...");
            List<Integer> targetNos = calcyDexMoveSetMapper.selectTopRankedPokedexNos();
            if (targetNos == null || targetNos.isEmpty()) {
                throw new IllegalStateException("pokedex 테이블에 rank_ 1~205 대상이 없습니다.");
            }
            details.add(String.format("대상 포켓몬 조회 완료: %d건", targetNos.size()));

            details.add("calcydex_move_sets 테이블의 기존 데이터 삭제 중...");
            calcyDexMoveSetMapper.deleteAll();
            details.add("기존 데이터 삭제 완료");

            Map<Integer, JsonNode> normalForms = new HashMap<>();
            details.add("개별 포켓몬 API에서 최신 노말 폼 데이터 조회 중...");
            for (Integer no : targetNos) {
                normalForms.put(no, calcyDexPokemonClient.fetchNormalForm(no));
            }
            details.add(String.format("최신 노말 폼 데이터 조회 완료: %d건", normalForms.size()));

            List<CalcyDexMoveSetVO> rows = new ArrayList<>();
            int totalCombinationCount = 0;
            for (Integer no : targetNos) {
                CalcyDexMoveSetCalculator.CalculationResult result =
                        calcyDexMoveSetCalculator.calculate(no, normalForms.get(no));
                rows.addAll(result.selectedMoveSets());
                totalCombinationCount += result.totalCombinationCount();
                details.add(String.format(
                        "포켓몬 번호 %d 계산 완료: 전체 %d개 조합, 저장 대상 %d개",
                        no, result.totalCombinationCount(), result.selectedMoveSets().size()));
            }

            int insertedCount = 0;
            for (int i = 0; i < rows.size(); i += MOVE_SET_BATCH_SIZE) {
                List<CalcyDexMoveSetVO> batch = rows.subList(
                        i, Math.min(i + MOVE_SET_BATCH_SIZE, rows.size()));
                calcyDexMoveSetMapper.insertBatch(batch);
                insertedCount += batch.size();
            }
            details.add(String.format("calcydex_move_sets 적재 완료: 총 %d건", insertedCount));

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("ok", true);
            result.put("pokemonCount", targetNos.size());
            result.put("combinationCount", totalCombinationCount);
            result.put("insertedCount", insertedCount);
            result.put("status", "SUCCESS");
            result.put("details", details);
            return result;
        } finally {
            lock.unlock();
        }
    }

    private String mapGenderRateToCode(int genderRate) {
        switch (genderRate) {
            case -1: return "00"; // 무성 (Genderless)
            case 0:  return "10"; // 남성 100% (Male only)
            case 1:  return "71"; // 1 ♀ : 7 ♂
            case 2:  return "31"; // 1 ♀ : 3 ♂
            case 4:  return "11"; // 1 ♀ : 1 ♂
            case 6:  return "13"; // 3 ♀ : 1 ♂
            case 7:  return "17"; // 7 ♀ : 1 ♂
            case 8:  return "01"; // 여성 100% (Female only)
            default:
                throw new IllegalArgumentException("지원되지 않는 gender_rate 값입니다: " + genderRate);
        }
    }

    private String mapPokemonClassToDv(String pokemonClass) {
        if (pokemonClass == null) return null;
        switch (pokemonClass) {
            case "POKEMON_CLASS_LEGENDARY":
                return "L";
            case "POKEMON_CLASS_MYTHIC":
                return "M";
            case "POKEMON_CLASS_ULTRA_BEAST":
                return "U";
            default:
                throw new IllegalArgumentException("지원되지 않는 pokemonClass 값입니다: " + pokemonClass);
        }
    }

    @Transactional
    public Map<String, Object> processPokedexStep2() throws Exception {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            File localFile = new File(GENDER_RATIO_LOCAL_PATH);
            long localSize = localFile.exists() ? localFile.length() : -1;
            details.add("로컬 CSV 파일 확인: " + (localFile.exists() ? "존재함 (" + localSize + " bytes)" : "존재하지 않음"));

            // 1. 원격 파일 정보 확인 (HEAD 요청)
            details.add("PokeAPI 원격 CSV 연결 시도 중 (" + GENDER_RATIO_REMOTE_URL + ")...");
            URL url = new URL(GENDER_RATIO_REMOTE_URL);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("HEAD");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            int responseCode = connection.getResponseCode();
            
            if (responseCode != HttpURLConnection.HTTP_OK) {
                connection.disconnect();
                details.add("원격 서버 연결 실패 (HTTP " + responseCode + "). 로컬 파일을 강제 사용합니다.");
            } else {
                long remoteSize = connection.getContentLengthLong();
                details.add("원격 CSV 파일 확인 완료: " + remoteSize + " bytes");
                connection.disconnect();

                // 크기가 다른 경우에만 다운로드
                if (localSize == remoteSize && localSize > 0) {
                    details.add("로컬 파일과 원격 CSV 파일의 크기가 동일합니다. 다운로드를 건너뜁니다.");
                } else {
                    details.add("최신 CSV 버전 다운로드 시작...");
                    HttpURLConnection downloadConn = (HttpURLConnection) url.openConnection();
                    downloadConn.setRequestMethod("GET");
                    downloadConn.setConnectTimeout(10000);
                    downloadConn.setReadTimeout(15000);
                    
                    if (downloadConn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                        File tempFile = new File(localFile.getParentFile(), "pokemon_species.csv.tmp");
                        try (InputStream in = downloadConn.getInputStream()) {
                            Files.copy(in, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        }
                        downloadConn.disconnect();
                        
                        if (tempFile.exists() && tempFile.length() > 0) {
                            Files.move(tempFile.toPath(), localFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                            details.add("원격 최신 CSV 파일을 로컬에 덮어씌웠습니다.");
                        } else {
                            if (tempFile.exists()) tempFile.delete();
                            details.add("오류: 다운로드된 임시 CSV 파일 크기가 0입니다. 기존 로컬 파일을 사용합니다.");
                        }
                    } else {
                        downloadConn.disconnect();
                        details.add("오류: 원격 CSV 파일 다운로드 실패. 기존 로컬 파일을 사용합니다.");
                    }
                }
            }

            // 2. CSV 파싱 및 DB 적재
            if (!localFile.exists()) {
                details.add("오류: 파싱할 로컬 CSV 파일이 없습니다.");
                return Map.of("ok", false, "message", "로컬 CSV 파일이 존재하지 않습니다.", "details", details);
            }

            details.add("로컬 pokemon_species.csv 파싱 시작...");
            List<PokemonSpeciesCsvVO> listToInsert = new ArrayList<>();
            byte[] csvBytes = Files.readAllBytes(localFile.toPath());
            String csvContent = new String(csvBytes, java.nio.charset.StandardCharsets.UTF_8);
            String[] lines = csvContent.split("\\r?\\n");

            int parsedLineCount = 0;
            for (int i = 1; i < lines.length; i++) { // Skip header row
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                
                String[] parts = line.split(",", -1);
                if (parts.length < 9) {
                    throw new IllegalArgumentException("CSV 데이터 행의 열 개수가 부족합니다. (라인 " + (i + 1) + ": 컬럼 개수 " + parts.length + ")");
                }
                try {
                    Integer id = Integer.parseInt(parts[0].trim());
                    Integer evolvesFromSpeciesId = parts[3].trim().isEmpty() ? null : Integer.parseInt(parts[3].trim());
                    Integer evolutionChainId = parts[4].trim().isEmpty() ? null : Integer.parseInt(parts[4].trim());
                    Integer genderRate = parts[8].trim().isEmpty() ? null : Integer.parseInt(parts[8].trim());
                    
                    PokemonSpeciesCsvVO vo = new PokemonSpeciesCsvVO();
                    vo.setId(id);
                    vo.setEvolvesFromSpeciesId(evolvesFromSpeciesId);
                    vo.setEvolutionChainId(evolutionChainId);
                    vo.setGenderRate(genderRate);
                    
                    listToInsert.add(vo);
                    parsedLineCount++;
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("CSV 데이터 형식 오류 (라인 " + (i + 1) + "): " + e.getMessage(), e);
                }
            }
            details.add(String.format("CSV 파싱 완료: 총 %d건 추출", parsedLineCount));

            // DB 비우기 및 벌크 인서트
            details.add("pokemon_species_csv 테이블의 기존 데이터를 비우는 중...");
            pokemonSpeciesCsvMapper.deleteAll();
            
            details.add("pokemon_species_csv 테이블 적재 시작 (500개씩 벌크 분할)...");
            int totalInserted = 0;
            int batchSize = 500;
            for (int i = 0; i < listToInsert.size(); i += batchSize) {
                List<PokemonSpeciesCsvVO> subList = listToInsert.subList(i, Math.min(i + batchSize, listToInsert.size()));
                pokemonSpeciesCsvMapper.insertBatch(subList);
                totalInserted += subList.size();
                details.add(String.format("데이터 적재 중... (%d/%d건)", totalInserted, listToInsert.size()));
            }

            details.add(String.format("최종 DB 적재 완료: 총 %d건", totalInserted));
            return Map.of("ok", true, "insertedCount", totalInserted, "status", "SUCCESS", "details", details);
        } catch (Exception e) {
            details.add("예외 발생: " + e.getMessage());
            return Map.of("ok", false, "message", "오류 발생: " + e.getMessage(), "details", details);
        } finally {
            lock.unlock();
        }
    }

    @Transactional
    public Map<String, Object> processPokedexStep2_5() throws Exception {
        lock.lock();
        List<String> details = new ArrayList<>();
        try {
            // 0. Update ID 809's evolution_chain_id and ID 916's gender_rate
            details.add("ID 809의 evolution_chain_id를 ID 808의 값으로 업데이트 중...");
            pokemonSpeciesCsvMapper.updateEvolutionChainIdFor809();
            details.add("ID 916의 gender_rate를 ID 915의 값으로 업데이트 중...");
            pokemonSpeciesCsvMapper.updateGenderRateFor916();

            details.add("pokemon_species_csv 데이터 조회 중...");
            List<PokemonSpeciesCsvVO> speciesList = pokemonSpeciesCsvMapper.selectAll();
            if (speciesList == null || speciesList.isEmpty()) {
                details.add("오류: pokemon_species_csv 테이블에 데이터가 없습니다. 스텝 2를 먼저 진행해 주세요.");
                return Map.of("ok", false, "message", "pokemon_species_csv 테이블에 데이터가 없습니다. 스텝 2를 먼저 진행해 주세요.", "details", details);
            }

            // 1. Group by evolution_chain_id to find the minimum id
            Map<Integer, Integer> minIdByChain = new HashMap<>();
            for (PokemonSpeciesCsvVO vo : speciesList) {
                if (vo.getEvolutionChainId() != null) {
                    minIdByChain.merge(vo.getEvolutionChainId(), vo.getId(), Math::min);
                }
            }

            for (PokemonSpeciesCsvVO vo : speciesList) {
                if (vo.getEvolutionChainId() != null) {
                    vo.setBaseNo(minIdByChain.get(vo.getEvolutionChainId()));
                } else {
                    vo.setBaseNo(null);
                }
            }
            details.add("1) evolution_chain_id 기준 base_no 계산 완료.");

            // 2. Calculate evl recursively
            Map<Integer, PokemonSpeciesCsvVO> map = new HashMap<>();
            for (PokemonSpeciesCsvVO vo : speciesList) {
                vo.setEvl(null); // Reset to force recalculation
                map.put(vo.getId(), vo);
            }

            for (PokemonSpeciesCsvVO vo : speciesList) {
                calculateEvl(vo, map);
            }
            details.add("2) evolves_from_species_id 기준 evl 계산 완료.");

            // 3. Update DB in batches
            details.add("DB 업데이트 시작 (500개씩 벌크 분할)...");
            int totalUpdated = 0;
            int batchSize = 500;
            for (int i = 0; i < speciesList.size(); i += batchSize) {
                List<PokemonSpeciesCsvVO> subList = speciesList.subList(i, Math.min(i + batchSize, speciesList.size()));
                pokemonSpeciesCsvMapper.updateBaseNoAndEvlBatch(subList);
                totalUpdated += subList.size();
                details.add(String.format("데이터 업데이트 중... (%d/%d건)", totalUpdated, speciesList.size()));
            }

            details.add(String.format("최종 DB 업데이트 완료: 총 %d건", totalUpdated));
            return Map.of("ok", true, "updatedCount", totalUpdated, "status", "SUCCESS", "details", details);
        } catch (Exception e) {
            details.add("예외 발생: " + e.getMessage());
            return Map.of("ok", false, "message", "오류 발생: " + e.getMessage(), "details", details);
        } finally {
            lock.unlock();
        }
    }

    private int calculateEvl(PokemonSpeciesCsvVO vo, Map<Integer, PokemonSpeciesCsvVO> map) {
        if (vo.getEvl() != null) {
            return vo.getEvl();
        }
        if (vo.getEvolvesFromSpeciesId() == null) {
            vo.setEvl(0);
            return 0;
        }
        PokemonSpeciesCsvVO parent = map.get(vo.getEvolvesFromSpeciesId());
        if (parent == null) {
            throw new IllegalStateException("데이터 정합성 오류: ID " + vo.getId() + "의 부모 ID " + vo.getEvolvesFromSpeciesId() + "를 찾을 수 없습니다.");
        }
        int parentEvl = calculateEvl(parent, map);
        vo.setEvl(parentEvl + 1);
        return parentEvl + 1;
    }
}
