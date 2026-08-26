package ordinal.third.pogo.pokedex.service;

import ordinal.third.pogo.data.PogoDataFileStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PokedexSourceClientTest {

    @TempDir
    Path tempDir;

    @Test
    void preservesExistingFileWhenRemoteDownloadFails() throws Exception {
        Path localFile = tempDir.resolve("pokedex.json");
        Files.writeString(localFile, "existing-data");
        PogoDataFileStore dataFileStore = mock(PogoDataFileStore.class);
        when(dataFileStore.prepare("pokedex/pokedex.json")).thenReturn(localFile);

        HttpURLConnection head = mock(HttpURLConnection.class);
        when(head.getResponseCode()).thenReturn(HttpURLConnection.HTTP_OK);
        when(head.getContentLengthLong()).thenReturn(999L);
        HttpURLConnection download = mock(HttpURLConnection.class);
        when(download.getResponseCode()).thenReturn(HttpURLConnection.HTTP_UNAVAILABLE);
        PokedexHttpConnectionFactory connectionFactory = mock(PokedexHttpConnectionFactory.class);
        when(connectionFactory.open(any(URL.class))).thenReturn(head, download);
        PokedexSourceClient client = new PokedexSourceClient(dataFileStore, connectionFactory);

        PokedexSourceClient.SourceFile result = client.refreshPokedex(new ArrayList<>());

        assertFalse(result.updated());
        assertEquals("existing-data", Files.readString(localFile));
        verify(head).disconnect();
        verify(download).disconnect();
    }
}
