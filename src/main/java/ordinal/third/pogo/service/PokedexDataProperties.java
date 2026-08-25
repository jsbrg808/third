package ordinal.third.pogo.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Component
@ConfigurationProperties(prefix = "pogo.data")
public class PokedexDataProperties {

    private Path directory = Path.of(
            System.getProperty("user.home"), ".third", "data");

    public Path getDirectory() {
        return directory;
    }

    public void setDirectory(Path directory) {
        this.directory = directory;
    }

    public Path resolve(String fileName) {
        return directory.toAbsolutePath().normalize().resolve(fileName);
    }
}
