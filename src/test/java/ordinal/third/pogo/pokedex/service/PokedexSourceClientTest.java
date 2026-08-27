package ordinal.third.pogo.pokedex.service;

import ordinal.third.pogo.data.PogoDataFileStore;
import ordinal.third.pogo.data.PogoDataProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PokedexSourceClientTest {

    @TempDir
    Path tempDir;

    private PokedexHttpConnectionFactory connectionFactory;
    private PokedexSourceClient client;

    @BeforeEach
    void setUp() {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        connectionFactory = mock(PokedexHttpConnectionFactory.class);
        client = new PokedexSourceClient(new PogoDataFileStore(properties), connectionFactory);
    }

    @Test
    void 로컬파일이없으면원격파일을다운로드한다() throws Exception {
        HttpURLConnection download = response(200, "new-data");
        when(download.getHeaderField("ETag")).thenReturn("etag-1");
        when(connectionFactory.open(any(URL.class))).thenReturn(download);

        PokedexSourceClient.SourceFile result =
                client.refreshPokedex(new ArrayList<>());

        assertTrue(result.updated());
        assertEquals("new-data", Files.readString(result.file().toPath()));
        assertTrue(Files.readString(tempDir.resolve(
                "pokedex/pokedex.json.http.properties")).contains("etag=etag-1"));
    }

    @Test
    void 조건부요청이NotModified이면기존파일을사용한다() throws Exception {
        Path localFile = localPokedex("existing-data");
        Files.writeString(localFile.resolveSibling("pokedex.json.http.properties"),
                "etag=etag-1\nlast-modified=Wed, 26 Aug 2026 00:00:00 GMT\n");
        HttpURLConnection notModified = response(304, "");
        when(connectionFactory.open(any(URL.class))).thenReturn(notModified);

        PokedexSourceClient.SourceFile result =
                client.refreshPokedex(new ArrayList<>());

        assertFalse(result.updated());
        assertEquals("existing-data", Files.readString(result.file().toPath()));
        verify(notModified).setRequestProperty("If-None-Match", "etag-1");
        verify(notModified).setRequestProperty(
                "If-Modified-Since", "Wed, 26 Aug 2026 00:00:00 GMT");
    }

    @Test
    void 기존로컬파일크기가원격과같으면최초메타데이터만등록한다() throws Exception {
        Path localFile = localPokedex("existing-data");
        HttpURLConnection head = response(200, "");
        when(head.getContentLengthLong()).thenReturn(Files.size(localFile));
        when(head.getHeaderField("ETag")).thenReturn("etag-current");
        when(connectionFactory.open(any(URL.class))).thenReturn(head);

        PokedexSourceClient.SourceFile result =
                client.refreshPokedex(new ArrayList<>());

        assertFalse(result.updated());
        assertEquals("existing-data", Files.readString(localFile));
        assertTrue(Files.readString(localFile.resolveSibling(
                "pokedex.json.http.properties")).contains("etag=etag-current"));
        verify(head).setRequestMethod("HEAD");
    }

    @Test
    void 원격다운로드실패시기존파일을보존한다() throws Exception {
        Path localFile = localPokedex("existing-data");
        HttpURLConnection unavailable = response(503, "");
        when(connectionFactory.open(any(URL.class))).thenReturn(unavailable);

        PokedexSourceClient.SourceFile result =
                client.refreshPokedex(new ArrayList<>());

        assertFalse(result.updated());
        assertEquals("existing-data", Files.readString(localFile));
    }

    @Test
    void 로컬파일과원격파일이모두없으면실패한다() throws Exception {
        HttpURLConnection unavailable = response(503, "");
        when(connectionFactory.open(any(URL.class))).thenReturn(unavailable);

        IOException exception = assertThrows(IOException.class,
                () -> client.refreshPokedex(new ArrayList<>()));

        assertTrue(exception.getMessage().contains("로컬 pokedex.json이 없고"));
    }

    private Path localPokedex(String content) throws Exception {
        Path path = tempDir.resolve("pokedex/pokedex.json");
        Files.createDirectories(path.getParent());
        Files.writeString(path, content);
        return path;
    }

    private HttpURLConnection response(int status, String body) throws Exception {
        HttpURLConnection connection = mock(HttpURLConnection.class);
        when(connection.getResponseCode()).thenReturn(status);
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream(
                body.getBytes(StandardCharsets.UTF_8)));
        return connection;
    }
}
