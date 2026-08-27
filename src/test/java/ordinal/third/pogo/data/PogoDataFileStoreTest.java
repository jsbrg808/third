package ordinal.third.pogo.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PogoDataFileStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void 외부데이터경로만준비하고소스리소스는복사하지않는다() throws Exception {
        Path result = store().prepare("pokedex/pokedex.json");

        assertEquals(tempDir.resolve("pokedex/pokedex.json"), result);
        assertTrue(Files.isDirectory(result.getParent()));
        assertFalse(Files.exists(result));
    }

    @Test
    void 이미있는외부파일은그대로사용한다() throws Exception {
        Path existing = tempDir.resolve("calcydex/normal-forms-00.tsv");
        Files.createDirectories(existing.getParent());
        Files.writeString(existing, "updated-data");

        Path result = store().prepare("calcydex/normal-forms-00.tsv");

        assertEquals("updated-data", Files.readString(result));
    }

    @Test
    void 기존루트도감파일을새하위디렉터리로복사한다() throws Exception {
        Path legacy = tempDir.resolve("pokedex.json");
        Files.writeString(legacy, "legacy-data");

        Path result = store().prepare("pokedex/pokedex.json");

        assertEquals("legacy-data", Files.readString(result));
        assertTrue(Files.exists(legacy));
    }

    @Test
    void 데이터루트밖의경로는거부한다() {
        assertThrows(IllegalArgumentException.class,
                () -> store().prepare("../outside.txt"));
    }

    private PogoDataFileStore store() {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        return new PogoDataFileStore(properties);
    }
}
