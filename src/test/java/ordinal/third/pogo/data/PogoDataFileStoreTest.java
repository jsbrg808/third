package ordinal.third.pogo.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PogoDataFileStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void pokedex와Calcydex를같은방식으로외부디렉터리에초기화한다() throws Exception {
        PogoDataFileStore store = store(Map.of(
                "classpath:data/pokedex/pokedex.json", "json-seed",
                "classpath:data/calcydex/normal-forms-00.tsv", "calcy-seed"));

        Path pokedex = store.prepare("pokedex/pokedex.json");
        Path calcydex = store.prepare("calcydex/normal-forms-00.tsv");

        assertEquals(tempDir.resolve("pokedex"), pokedex.getParent());
        assertEquals(tempDir.resolve("calcydex"), calcydex.getParent());
        assertEquals("json-seed", Files.readString(pokedex));
        assertEquals("calcy-seed", Files.readString(calcydex));
    }

    @Test
    void 이미있는외부파일은기본리소스로덮어쓰지않는다() throws Exception {
        Path existing = tempDir.resolve("calcydex/normal-forms-00.tsv");
        Files.createDirectories(existing.getParent());
        Files.writeString(existing, "updated-data");

        Path result = store(Map.of(
                "classpath:data/calcydex/normal-forms-00.tsv", "calcy-seed"))
                .prepare("calcydex/normal-forms-00.tsv");

        assertEquals("updated-data", Files.readString(result));
    }

    @Test
    void 기존루트도감파일을새하위디렉터리로복사한다() throws Exception {
        Path legacy = tempDir.resolve("pokedex.json");
        Files.writeString(legacy, "legacy-data");

        Path result = store(Map.of()).prepare("pokedex/pokedex.json");

        assertEquals("legacy-data", Files.readString(result));
        assertTrue(Files.exists(legacy));
    }

    @Test
    void 데이터루트밖의경로는거부한다() {
        PogoDataFileStore store = store(Map.of());

        assertThrows(IllegalArgumentException.class, () -> store.prepare("../outside.txt"));
    }

    private PogoDataFileStore store(Map<String, String> resources) {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir);
        return new PogoDataFileStore(properties, resourceLoader(resources));
    }

    private ResourceLoader resourceLoader(Map<String, String> resources) {
        return new ResourceLoader() {
            @Override
            public Resource getResource(String location) {
                String content = resources.get(location);
                return content == null
                        ? new ByteArrayResource(new byte[0]) {
                            @Override
                            public boolean exists() {
                                return false;
                            }
                        }
                        : new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8));
            }

            @Override
            public ClassLoader getClassLoader() {
                return getClass().getClassLoader();
            }
        };
    }
}
