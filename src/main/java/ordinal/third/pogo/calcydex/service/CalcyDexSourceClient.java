package ordinal.third.pogo.calcydex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import ordinal.third.pogo.data.PogoDataFileStore;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

@Component
@RequiredArgsConstructor
public class CalcyDexSourceClient {

    static final String SOURCE_URL =
            "https://pokemon-go-api.github.io/pokemon-go-api/api/pokedex.json";
    static final String HASHES_URL =
            "https://pokemon-go-api.github.io/pokemon-go-api/api/hashes.json";
    private static final String SOURCE_HASH_PATH = "calcydex/source-pokedex.sha512";

    private final ObjectMapper objectMapper;
    private final PogoDataFileStore dataFileStore;
    private final CalcyDexHttpConnectionFactory connectionFactory;
    private final CalcyDexTsvUpdater tsvUpdater;

    public boolean refresh(List<String> details) throws IOException {
        Path hashFile = dataFileStore.prepare(SOURCE_HASH_PATH);
        String currentHash = readHash(hashFile);
        String remoteHash = fetchRemoteHash(details);
        if (remoteHash == null) {
            return false;
        }
        if (remoteHash.equalsIgnoreCase(currentHash)) {
            details.add("CalcyDex 원본 데이터가 최신입니다. 다운로드를 건너뜁니다.");
            return false;
        }

        details.add("CalcyDex 원본 Pokédex 변경 확인. 최신 데이터 다운로드 중...");
        JsonNode source = downloadSource();
        int pokemonCount = tsvUpdater.update(source, remoteHash);
        writeHash(hashFile, remoteHash);
        details.add("CalcyDex TSV 갱신 완료: " + pokemonCount + "건");
        return true;
    }

    private String fetchRemoteHash(List<String> details) throws IOException {
        HttpURLConnection connection = open(HASHES_URL, 5000, 5000);
        try {
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                details.add("CalcyDex 최신 버전 확인 실패 (HTTP " + responseCode
                        + "). 기존 TSV를 사용합니다.");
                return null;
            }
            try (InputStream input = connection.getInputStream()) {
                String hash = objectMapper.readTree(input)
                        .path("sha512")
                        .path("pokedex.json")
                        .asText();
                if (hash.isBlank()) {
                    throw new IOException("CalcyDex 원본 해시 응답에 pokedex.json이 없습니다.");
                }
                return hash;
            }
        } finally {
            connection.disconnect();
        }
    }

    private JsonNode downloadSource() throws IOException {
        HttpURLConnection connection = open(SOURCE_URL, 10000, 30000);
        try {
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("CalcyDex 원본 다운로드 실패 (HTTP " + responseCode + ")");
            }
            try (InputStream input = connection.getInputStream()) {
                return objectMapper.readTree(input);
            }
        } finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection open(String value, int connectTimeout, int readTimeout)
            throws IOException {
        URL url = URI.create(value).toURL();
        HttpURLConnection connection = connectionFactory.open(url);
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(connectTimeout);
        connection.setReadTimeout(readTimeout);
        return connection;
    }

    private String readHash(Path hashFile) throws IOException {
        return Files.exists(hashFile)
                ? Files.readString(hashFile, StandardCharsets.UTF_8).trim()
                : "";
    }

    private void writeHash(Path hashFile, String hash) throws IOException {
        Path temporary = hashFile.resolveSibling(hashFile.getFileName() + ".tmp");
        try {
            Files.writeString(temporary, hash + System.lineSeparator(), StandardCharsets.UTF_8);
            Files.move(temporary, hashFile, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
