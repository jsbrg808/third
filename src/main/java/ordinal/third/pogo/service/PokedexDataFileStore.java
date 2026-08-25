package ordinal.third.pogo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
@RequiredArgsConstructor
public class PokedexDataFileStore {

    private static final String POKEDEX_FILE = "pokedex.json";
    private static final String SPECIES_FILE = "pokemon_species.csv";

    private final PokedexDataProperties properties;
    private final ResourceLoader resourceLoader;

    public Path pokedexFile() throws IOException {
        return prepare(POKEDEX_FILE);
    }

    public Path speciesFile() throws IOException {
        return prepare(SPECIES_FILE);
    }

    private Path prepare(String fileName) throws IOException {
        Path target = properties.resolve(fileName);
        Files.createDirectories(target.getParent());
        if (Files.exists(target)) {
            return target;
        }

        Resource seed = resourceLoader.getResource("classpath:" + fileName);
        if (!seed.exists()) {
            return target;
        }
        try (InputStream input = seed.getInputStream()) {
            Files.copy(input, target);
        }
        return target;
    }
}
