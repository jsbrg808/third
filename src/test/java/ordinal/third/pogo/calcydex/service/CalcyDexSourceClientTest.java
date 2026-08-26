package ordinal.third.pogo.calcydex.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import ordinal.third.pogo.data.PogoDataFileStore;
import ordinal.third.pogo.data.PogoDataProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CalcyDexSourceClientTest {

    @TempDir
    Path tempDir;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private CalcyDexHttpConnectionFactory connectionFactory;
    private CalcyDexTsvUpdater tsvUpdater;
    private CalcyDexSourceClient sourceClient;
    private Path hashFile;

    @BeforeEach
    void setUp() throws Exception {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        PogoDataFileStore dataFileStore = new PogoDataFileStore(
                properties, new DefaultResourceLoader());
        connectionFactory = mock(CalcyDexHttpConnectionFactory.class);
        tsvUpdater = mock(CalcyDexTsvUpdater.class);
        sourceClient = new CalcyDexSourceClient(
                objectMapper, dataFileStore, connectionFactory, tsvUpdater);
        hashFile = tempDir.resolve("calcydex/source-pokedex.sha512");
        Files.createDirectories(hashFile.getParent());
    }

    @Test
    void 해시가같으면원본다운로드를생략한다() throws Exception {
        Files.writeString(hashFile, "same-hash");
        HttpURLConnection hashes = response(200,
                "{\"sha512\":{\"pokedex.json\":\"same-hash\"}}");
        when(connectionFactory.open(any())).thenReturn(hashes);
        var details = new ArrayList<String>();

        boolean updated = sourceClient.refresh(details);

        assertFalse(updated);
        assertTrue(details.stream().anyMatch(detail -> detail.contains("다운로드를 건너뜁니다")));
        verify(tsvUpdater, never()).update(any(), any());
        verify(hashes).disconnect();
    }

    @Test
    void 해시가다르면다운로드하고성공후해시를교체한다() throws Exception {
        Files.writeString(hashFile, "old-hash");
        HttpURLConnection hashes = response(200,
                "{\"sha512\":{\"pokedex.json\":\"new-hash\"}}");
        HttpURLConnection source = response(200, "[{\"dexNr\":1}]");
        when(connectionFactory.open(any())).thenReturn(hashes, source);
        when(tsvUpdater.update(any(), any())).thenReturn(1);
        var details = new ArrayList<String>();

        boolean updated = sourceClient.refresh(details);

        assertTrue(updated);
        assertEquals("new-hash", Files.readString(hashFile).trim());
        verify(tsvUpdater).update(any(), org.mockito.ArgumentMatchers.eq("new-hash"));
        verify(hashes).disconnect();
        verify(source).disconnect();
    }

    @Test
    void 변환에실패하면기존해시를유지한다() throws Exception {
        Files.writeString(hashFile, "old-hash");
        HttpURLConnection hashes = response(200,
                "{\"sha512\":{\"pokedex.json\":\"new-hash\"}}");
        HttpURLConnection source = response(200, "[{\"dexNr\":1}]");
        when(connectionFactory.open(any())).thenReturn(hashes, source);
        when(tsvUpdater.update(any(), any())).thenThrow(new java.io.IOException("invalid source"));

        assertThrows(java.io.IOException.class,
                () -> sourceClient.refresh(new ArrayList<>()));

        assertEquals("old-hash", Files.readString(hashFile));
    }

    private HttpURLConnection response(int status, String body) throws Exception {
        HttpURLConnection connection = mock(HttpURLConnection.class);
        when(connection.getResponseCode()).thenReturn(status);
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream(
                body.getBytes(StandardCharsets.UTF_8)));
        return connection;
    }
}
