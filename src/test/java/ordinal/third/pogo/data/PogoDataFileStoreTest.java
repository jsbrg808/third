package ordinal.third.pogo.data;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PogoDataFileStore 경로 검증/레거시 파일 마이그레이션")
class PogoDataFileStoreTest {

    @TempDir
    Path tempDir;

    private PogoDataFileStore newFileStore() {
        PogoDataProperties properties = new PogoDataProperties();
        properties.setDirectory(tempDir.resolve("data"));
        return new PogoDataFileStore(properties);
    }

    @Test
    @DisplayName("정상 상대 경로는 루트 디렉터리 하위의 파일 경로를 반환하고 부모 디렉터리를 만든다")
    void prepare_resolvesRelativePathUnderRoot() throws IOException {
        PogoDataFileStore store = newFileStore();

        Path target = store.prepare("pokedex/pokedex.json");

        assertThat(target).isEqualTo(tempDir.resolve("data").resolve("pokedex").resolve("pokedex.json"));
        assertThat(target.getParent()).exists();
    }

    @Test
    @DisplayName("절대 경로는 IllegalArgumentException 이 발생한다")
    void prepare_rejectsAbsolutePath() {
        PogoDataFileStore store = newFileStore();

        assertThatThrownBy(() -> store.prepare(tempDir.resolve("evil.json").toString()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("상대 경로");
    }

    @Test
    @DisplayName("상위 디렉터리 탈출(..) 경로는 IllegalArgumentException 이 발생한다")
    void prepare_rejectsParentDirectoryTraversal() {
        PogoDataFileStore store = newFileStore();

        String value = Windows.isOsWindows() ? "..\\evil.json" : "../evil.json";
        assertThatThrownBy(() -> store.prepare(value))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("상대 경로");
    }

    @Test
    @DisplayName("새 파일이면 파일은 만들지 않고 경로만 반환한다")
    void prepare_doesNotCreateFileWhenMissing() throws IOException {
        PogoDataFileStore store = newFileStore();

        Path target = store.prepare("calcydex/normal-forms-00.tsv");

        assertThat(target).doesNotExist();
    }

    @Test
    @DisplayName("이미 파일이 있으면 그 경로를 그대로 반환한다")
    void prepare_returnsExistingFile() throws IOException {
        PogoDataFileStore store = newFileStore();
        Path target = store.prepare("pokedex/pokedex.json");
        Files.write(target, "existing".getBytes());

        Path result = store.prepare("pokedex/pokedex.json");

        assertThat(result).isEqualTo(target);
        assertThat(result).hasContent("existing");
    }

    @Test
    @DisplayName("하위 경로에 파일이 없고 레거시 평면 경로에 파일이 있으면 복사해 온다")
    void prepare_migratesLegacyFlatLayoutFile() throws IOException {
        PogoDataFileStore store = newFileStore();
        Path legacy = tempDir.resolve("data").resolve("pokedex.json");
        Files.createDirectories(legacy.getParent());
        Files.write(legacy, "legacy-content".getBytes());

        Path target = store.prepare("pokedex/pokedex.json");

        assertThat(target).hasContent("legacy-content");
        // 레거시 파일은 남겨 둔다
        assertThat(legacy).exists();
    }

    @Test
    @DisplayName("상대 경로와 레거시 경로가 같으면 복사하지 않는다")
    void prepare_skipsCopyWhenTargetEqualsLegacy() throws IOException {
        PogoDataFileStore store = newFileStore();

        // 평면 경로 요청: target == legacy
        Path target = store.prepare("pokedex.json");

        assertThat(target).isEqualTo(tempDir.resolve("data").resolve("pokedex.json"));
        assertThat(target).doesNotExist();
    }

    private static final class Windows {
        static boolean isOsWindows() {
            return System.getProperty("os.name", "").toLowerCase().contains("win");
        }
    }
}
