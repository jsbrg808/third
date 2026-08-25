package ordinal.third.pogo.service;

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
import static org.junit.jupiter.api.Assertions.assertTrue;

class PokedexDataFileStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void seedsExternalDataDirectoryFromClasspathResources() throws Exception {
        PokedexDataProperties properties = properties();
        PokedexDataFileStore store = new PokedexDataFileStore(
                properties,
                resourceLoader(Map.of(
                        "classpath:pokedex.json", "json-seed",
                        "classpath:pokemon_species.csv", "csv-seed")));

        Path pokedex = store.pokedexFile();
        Path species = store.speciesFile();

        assertEquals(tempDir.toAbsolutePath().normalize(), pokedex.getParent());
        assertEquals("json-seed", Files.readString(pokedex));
        assertEquals("csv-seed", Files.readString(species));
    }

    @Test
    void preservesExistingExternalFile() throws Exception {
        PokedexDataProperties properties = properties();
        Path existing = properties.resolve("pokedex.json");
        Files.writeString(existing, "downloaded-data");
        PokedexDataFileStore store = new PokedexDataFileStore(
                properties,
                resourceLoader(Map.of("classpath:pokedex.json", "json-seed")));

        Path result = store.pokedexFile();

        assertTrue(Files.exists(result));
        assertEquals("downloaded-data", Files.readString(result));
    }

    private PokedexDataProperties properties() throws Exception {
        Files.createDirectories(tempDir);
        PokedexDataProperties properties = new PokedexDataProperties();
        properties.setDirectory(tempDir);
        return properties;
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
