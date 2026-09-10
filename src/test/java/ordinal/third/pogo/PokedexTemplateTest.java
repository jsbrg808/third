package ordinal.third.pogo;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

class PokedexTemplateTest {

    @Test
    void pageContainsEveryWorkflowControlInExecutionOrder() throws IOException {
        String template = readClasspathResource("templates/pogo/pokedex.html");
        var document = Jsoup.parse(template);

        for (String id : new String[]{
            "chkStep1", "chkStep1_5", "chkStep1_6", "chkStep2",
            "chkStep2_5", "chkStep3", "chkStep3_1", "chkStep4"}) {
            assertNotNull(document.getElementById(id), id);
        }

        assertInOrder(template,
            "key:      'step1'",
            "key:      'step1_5'",
            "key:      'step1_6'",
            "key:      'step2'",
            "key:      'step2_5'",
            "key:      'step3'",
            "key:      'step3_1'",
            "key:      'moveSets'");
    }

    @Test
    void logMessagesDescribeCoreProcessingAndResultPerStep() throws IOException {
        String template = readClasspathResource("templates/pogo/pokedex.html");

        assertStepBlockContains(template, "step1", "step1_5",
            "데이터 처리: 기본형·지역 폼 파싱 및 암컷 이미지(image_g2) 매핑 완료",
            "결과: pokedex_json 테이블 전체 교체 적재");

        assertStepBlockContains(template, "step1_5", "step1_6",
            "데이터 처리: 지가르데(Zygarde) 10% 폼 스탯 보정 및 Level 50 최대 CP 계산 완료",
            "결과: pokedex_json 테이블 evolution·max_cp 컬럼",
            "업데이트");

        assertStepBlockContains(template, "step1_6", "step2",
            "데이터 처리: 스텝1.6.sql 실행하여 폼 번호(dex_form_nr) 계산 완료",
            "결과: pokedex_json 테이블 dex_form_nr 컬럼 반영 완료");

        assertStepBlockContains(template, "step2", "step2_5",
            "결과: pokemon_species_csv 테이블 전체 교체 적재");

        assertStepBlockContains(template, "step2_5", "step3",
            "데이터 처리: ID 809/916 예외 데이터 보정 후 base_no·evl(진화 단계) 계산 완료",
            "결과: pokemon_species_csv 테이블 base_no·evl 컬럼");

        assertStepBlockContains(template, "step3", "step3_1",
            "데이터 처리: 기본형 포켓몬 필터링 후 최대 CP·도감번호 기준 정렬, 랭킹(rank_) 부여 완료",
            "결과: pokedex 테이블 이름·분류·rank_");

        assertStepBlockContains(template, "step3_1", "moveSets",
            "데이터 처리: base_no·evl·성비(gndr_rt) 매핑 완료",
            "결과: pokedex 테이블 base_no·evl·gndr_rt 컬럼");

        assertStepBlockContains(template, "moveSets", "];",
            "원본 처리: CalcyDex(Calcy IV) 최신 상태 확인, 기존 데이터 재사용",
            "원본 처리: CalcyDex(Calcy IV) 신규 릴리스 다운로드 및 갱신 완료",
            "데이터 처리: 상위 랭킹(rank 1~205)",
            "결과: calcydex 테이블 전체 교체 적재");

        // step1.5 no longer claims the female-image mapping that actually happens in step1.
        assertTrue(template.indexOf("암컷 이미지") == template.lastIndexOf("암컷 이미지"),
            "'암컷 이미지' 문구는 스텝1에만 한 번 등장해야 합니다.");
    }

    @Test
    void stepLabelsHaveNoSpaceBetweenNameAndNumber() throws IOException {
        String template = readClasspathResource("templates/pogo/pokedex.html");

        for (String label : new String[]{
            "'스텝1'", "'스텝1.5'", "'스텝1.6'", "'스텝2'",
            "'스텝2.5'", "'스텝3'", "'스텝3.1'", "'스텝4'"}) {
            assertTrue(template.contains("label:    " + label),
                "label 문구는 공백 없이 " + label + " 형태여야 합니다.");
        }

        assertTrue(
            java.util.regex.Pattern.compile("스텝\\s+[0-9]").matcher(template).find() == false,
            "'스텝'과 숫자 사이에 공백이 있는 문구가 남아 있습니다.");
    }

    @Test
    void runtimeFormNumberScriptIsPackaged() throws IOException {
        String script = readClasspathResource(
                "sql/runtime/스텝1.6.sql");

        assertTrue(script.contains("update pokedex_json set dex_form_nr"));
    }

    @Test
    void moveSetNamesAreLimitedToFiveCharactersWhenInserted() throws IOException {
        String mapper = readClasspathResource(
            "mapper/pogo/calcydex/CalcyDexMoveSet.xml");

        assertTrue(mapper.contains("LEFT(#{item.nrmlMove}, 5)"));
        assertTrue(mapper.contains("LEFT(#{item.spclMove}, 5)"));
    }

    private void assertStepBlockContains(
            String template, String stepKey, String nextStepKey, String... expected) {
        int start = template.indexOf("key:      '" + stepKey + "'");
        assertTrue(start >= 0, "'" + stepKey + "' 스텝 블록을 찾을 수 없습니다.");
        int end = template.indexOf(nextStepKey, start);
        assertTrue(end > start, "'" + stepKey + "' 다음 경계(" + nextStepKey + ")를 찾을 수 없습니다.");
        String block = template.substring(start, end);

        for (String value : expected) {
            assertTrue(block.contains(value),
                "'" + stepKey + "' 블록에 '" + value + "' 문구가 있어야 합니다.");
        }
    }

    private void assertInOrder(String source, String... values) {
        int previous = -1;
        for (String value : values) {
            int current = source.indexOf(value);
            assertTrue(current > previous, value);
            previous = current;
        }
    }

    private String readClasspathResource(String path) throws IOException {
        try (var input = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(input, path + " 리소스가 존재해야 합니다.");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
