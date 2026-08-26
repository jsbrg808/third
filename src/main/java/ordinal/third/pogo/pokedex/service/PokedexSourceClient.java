package ordinal.third.pogo.pokedex.service;

import lombok.RequiredArgsConstructor;
import ordinal.third.pogo.data.PogoDataFileStore;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PokedexSourceClient {

    private static final String POKEDEX_URL =
            "https://pokemon-go-api.github.io/pokemon-go-api/api/pokedex.json";
    private static final String SPECIES_URL =
            "https://raw.githubusercontent.com/PokeAPI/pokeapi/master/data/v2/csv/pokemon_species.csv";

    private final PogoDataFileStore dataFileStore;
    private final PokedexHttpConnectionFactory connectionFactory;

    public SourceFile refreshPokedex(List<String> details) throws Exception {
        File localFile = dataFileStore.prepare("pokedex/pokedex.json").toFile();
        long localSize = localFile.exists() ? localFile.length() : -1;
        details.add("로컬 파일 확인: " + (localFile.exists()
                ? "존재함 (" + localSize + " bytes)" : "존재하지 않음"));
        details.add("원격 서버 연결 시도 중 (" + POKEDEX_URL + ")...");

        URL url = URI.create(POKEDEX_URL).toURL();
        Long remoteSize = remoteSize(url, details, "원격 파일");
        if (remoteSize == null) {
            return new SourceFile(localFile, false);
        }
        if (localSize == remoteSize && localSize > 0) {
            details.add("로컬 파일과 원격 파일의 크기가 동일합니다. 다운로드를 건너뜁니다.");
            return new SourceFile(localFile, false);
        }

        details.add("최신 버전 다운로드 시작...");
        boolean updated = download(
                url,
                localFile,
                "pokedex.json.tmp",
                "임시 파일을 공식 pokedex.json 파일로 교체 완료했습니다.",
                "오류: 다운로드된 임시 파일 크기가 0입니다. 기존 로컬 파일을 사용합니다.",
                "오류: 원격 파일 다운로드 실패. 기존 로컬 파일을 사용합니다.",
                details,
                true);
        return new SourceFile(localFile, updated);
    }

    public SourceFile refreshSpecies(List<String> details) throws Exception {
        File localFile = dataFileStore.prepare("pokedex/pokemon_species.csv").toFile();
        long localSize = localFile.exists() ? localFile.length() : -1;
        details.add("로컬 CSV 파일 확인: " + (localFile.exists()
                ? "존재함 (" + localSize + " bytes)" : "존재하지 않음"));
        details.add("PokeAPI 원격 CSV 연결 시도 중 (" + SPECIES_URL + ")...");

        URL url = URI.create(SPECIES_URL).toURL();
        Long remoteSize = remoteSize(url, details, "원격 CSV 파일");
        if (remoteSize == null) {
            return new SourceFile(localFile, false);
        }
        if (localSize == remoteSize && localSize > 0) {
            details.add("로컬 파일과 원격 CSV 파일의 크기가 동일합니다. 다운로드를 건너뜁니다.");
            return new SourceFile(localFile, false);
        }

        details.add("최신 CSV 버전 다운로드 시작...");
        boolean updated = download(
                url,
                localFile,
                "pokemon_species.csv.tmp",
                "원격 최신 CSV 파일을 로컬에 덮어씌웠습니다.",
                "오류: 다운로드된 임시 CSV 파일 크기가 0입니다. 기존 로컬 파일을 사용합니다.",
                "오류: 원격 CSV 파일 다운로드 실패. 기존 로컬 파일을 사용합니다.",
                details,
                false);
        return new SourceFile(localFile, updated);
    }

    private Long remoteSize(URL url, List<String> details, String sourceName) throws Exception {
        HttpURLConnection connection = connectionFactory.open(url);
        try {
            connection.setRequestMethod("HEAD");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                details.add("원격 서버 연결 실패 (HTTP " + responseCode
                        + "). 로컬 파일을 강제 사용합니다.");
                return null;
            }
            long size = connection.getContentLengthLong();
            details.add(sourceName + " 확인 완료: " + size + " bytes");
            return size;
        } finally {
            connection.disconnect();
        }
    }

    private boolean download(
            URL url,
            File localFile,
            String tempFileName,
            String successMessage,
            String emptyMessage,
            String failureMessage,
            List<String> details,
            boolean reportTempPath) throws Exception {
        HttpURLConnection connection = connectionFactory.open(url);
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                details.add(failureMessage);
                return false;
            }

            File tempFile = new File(localFile.getParentFile(), tempFileName);
            if (reportTempPath) {
                details.add("임시 다운로드 파일 생성: " + tempFile.getAbsolutePath());
            }
            try (InputStream input = connection.getInputStream()) {
                Files.copy(input, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            if (!tempFile.exists() || tempFile.length() == 0) {
                Files.deleteIfExists(tempFile.toPath());
                details.add(emptyMessage);
                return false;
            }
            Files.move(tempFile.toPath(), localFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            details.add(successMessage);
            return true;
        } finally {
            connection.disconnect();
        }
    }

    public record SourceFile(File file, boolean updated) {
    }
}
