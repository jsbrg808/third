package ordinal.third.pogo.calcydex.service;

import ordinal.third.pogo.data.PogoDataFileStore;
import ordinal.third.pogo.data.PogoDataProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CalcyDexSourceClientTest {

    @TempDir
    Path tempDir;

    private CalcyDexHttpConnectionFactory connectionFactory;
    private CalcyDexTsvUpdater tsvUpdater;
    private CalcyDexSourceClient sourceClient;
    private Path metadataFile;

    @BeforeEach
    void setUp() throws Exception {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        PogoDataFileStore dataFileStore = new PogoDataFileStore(properties);
        connectionFactory = mock(CalcyDexHttpConnectionFactory.class);
        tsvUpdater = mock(CalcyDexTsvUpdater.class);
        sourceClient = new CalcyDexSourceClient(dataFileStore, connectionFactory, tsvUpdater);
        metadataFile = tempDir.resolve(CalcyDexSourceClient.SOURCE_METADATA_PATH);
        Files.createDirectories(metadataFile.getParent());
    }

    @Test
    void 릴리스식별자가같으면Xapk다운로드를생략한다() throws Exception {
        writeMetadata("tesmath.calcy_344110_build", "3.44", "old-sha");
        HttpURLConnection latest = redirect("tesmath.calcy_344110_build", "3.44");
        when(connectionFactory.open(any())).thenReturn(latest);
        when(tsvUpdater.localDataVersion()).thenReturn(Optional.of("3.44"));
        var details = new ArrayList<String>();

        boolean updated = sourceClient.refresh(details);

        assertFalse(updated);
        assertTrue(details.stream().anyMatch(detail -> detail.contains("다운로드를 건너뜁니다")));
        verify(tsvUpdater, never()).update(any(), any(), any());
        verify(latest).disconnect();
    }

    @Test
    void 릴리스가같아도로컬Tsv가없으면다시생성한다() throws Exception {
        writeMetadata("tesmath.calcy_344110_build", "3.44", "old-sha");
        HttpURLConnection latest = redirect("tesmath.calcy_344110_build", "3.44");
        HttpURLConnection download = response(200,
                xapk("sqlite-data".getBytes(StandardCharsets.UTF_8)));
        when(connectionFactory.open(any())).thenReturn(latest, download);
        when(tsvUpdater.localDataVersion()).thenReturn(Optional.empty());
        when(tsvUpdater.update(any(), eq("3.44"), any())).thenReturn(1);

        boolean updated = sourceClient.refresh(new ArrayList<>());

        assertTrue(updated);
        verify(tsvUpdater).update(any(), eq("3.44"), any());
    }

    @Test
    void 기존Tsv버전이최신이면최초메타데이터만등록한다() throws Exception {
        HttpURLConnection latest = redirect("tesmath.calcy_344110_build", "3.44");
        when(connectionFactory.open(any())).thenReturn(latest);
        when(tsvUpdater.localDataVersion()).thenReturn(Optional.of("3.44"));

        boolean updated = sourceClient.refresh(new ArrayList<>());

        assertFalse(updated);
        assertTrue(Files.readString(metadataFile)
                .contains("release-id=tesmath.calcy_344110_build"));
        verify(tsvUpdater, never()).update(any(), any(), any());
    }

    @Test
    void 새릴리스면Xapk의GamestatsDb로Tsv를갱신하고메타데이터를교체한다() throws Exception {
        writeMetadata("tesmath.calcy_344110_build", "3.44", "old-sha");
        HttpURLConnection latest = redirect("tesmath.calcy_345000_newbuild", "3.45");
        byte[] xapk = xapk("sqlite-data".getBytes(StandardCharsets.UTF_8));
        HttpURLConnection download = response(200, xapk);
        when(connectionFactory.open(any())).thenReturn(latest, download);
        doAnswer(invocation -> {
            Path database = invocation.getArgument(0);
            assertTrue(Files.isRegularFile(database));
            assertEquals("sqlite-data", Files.readString(database));
            return 1;
        }).when(tsvUpdater).update(any(), eq("3.45"), any());

        boolean updated = sourceClient.refresh(new ArrayList<>());

        assertTrue(updated);
        String metadata = Files.readString(metadataFile);
        assertTrue(metadata.contains("release-id=tesmath.calcy_345000_newbuild"));
        assertTrue(metadata.contains("version=3.45"));
        assertTrue(metadata.matches("(?s).*sha256=[0-9A-F]{64}.*"));
        verify(download).disconnect();
    }

    @Test
    void Tsv생성실패시기존메타데이터를유지한다() throws Exception {
        String original = metadata("tesmath.calcy_344110_build", "3.44", "old-sha");
        Files.writeString(metadataFile, original);
        HttpURLConnection latest = redirect("tesmath.calcy_345000_newbuild", "3.45");
        HttpURLConnection download = response(200,
                xapk("invalid-db".getBytes(StandardCharsets.UTF_8)));
        when(connectionFactory.open(any())).thenReturn(latest, download);
        when(tsvUpdater.update(any(), any(), any()))
                .thenThrow(new java.io.IOException("invalid source"));

        assertThrows(java.io.IOException.class,
                () -> sourceClient.refresh(new ArrayList<>()));

        assertEquals(original, Files.readString(metadataFile));
    }

    private HttpURLConnection redirect(String releaseId, String version) throws Exception {
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(
                releaseId.getBytes(StandardCharsets.UTF_8));
        HttpURLConnection connection = mock(HttpURLConnection.class);
        when(connection.getResponseCode()).thenReturn(302);
        when(connection.getHeaderField("Location")).thenReturn(
                "https://data.example/XAPK/" + encoded
                        + "?filename=Calcy+IV_" + version + "_APKPure.xapk&token=temporary");
        return connection;
    }

    private HttpURLConnection response(int status, byte[] body) throws Exception {
        HttpURLConnection connection = mock(HttpURLConnection.class);
        when(connection.getResponseCode()).thenReturn(status);
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream(body));
        return connection;
    }

    private byte[] xapk(byte[] database) throws Exception {
        byte[] apk = zip("assets/gamestats/gamestats.db", database);
        return zip("tesmath.calcy.apk", apk);
    }

    private byte[] zip(String entryName, byte[] content) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry(entryName));
            zip.write(content);
            zip.closeEntry();
        }
        return output.toByteArray();
    }

    private void writeMetadata(String releaseId, String version, String sha256) throws Exception {
        Files.writeString(metadataFile, metadata(releaseId, version, sha256));
    }

    private String metadata(String releaseId, String version, String sha256) {
        return "release-id=" + releaseId + System.lineSeparator()
                + "version=" + version + System.lineSeparator()
                + "sha256=" + sha256 + System.lineSeparator();
    }
}
