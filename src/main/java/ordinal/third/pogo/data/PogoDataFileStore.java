package ordinal.third.pogo.data;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PogoDataFileStore {

    private static final String CLASSPATH_ROOT = "classpath:data/";

    private final PogoDataProperties properties;
    private final ResourceLoader resourceLoader;

    public Path prepare(String relativePath) throws IOException {
        Path relative = safeRelativePath(relativePath);
        Path target = properties.resolve(relative);
        Files.createDirectories(target.getParent());
        if (Files.exists(target)) {
            return target;
        }

        Path legacy = properties.resolve(relative.getFileName());
        if (!legacy.equals(target) && Files.exists(legacy)) {
            Files.copy(legacy, target);
            return target;
        }

        Resource seed = resourceLoader.getResource(
            CLASSPATH_ROOT + relative.toString().replace('\\', '/'));
        if (seed.exists()) {
            try (InputStream input = seed.getInputStream()) {
                Files.copy(input, target);
            }
        }
        return target;
    }

    private Path safeRelativePath(String value) {
        Path relative = Path.of(value).normalize();
        if (relative.isAbsolute() || relative.startsWith("..")) {
            throw new IllegalArgumentException("데이터 경로는 상대 경로여야 합니다: " + value);
        }
        return relative;
    }
}
