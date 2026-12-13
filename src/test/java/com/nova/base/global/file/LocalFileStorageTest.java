package com.nova.base.global.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFileStorageTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T00:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path root;

    private LocalFileStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalFileStorage(new FileProperties(root.toString(), List.of("txt"), null), CLOCK);
    }

    @Test
    @DisplayName("날짜 폴더(yyyy/MM/dd)에 저장하고 같은 내용을 읽을 수 있다")
    void storeAndLoad() throws Exception {
        String path = storage.store(new ByteArrayInputStream("안녕".getBytes(StandardCharsets.UTF_8)), "a.txt");

        assertThat(path).isEqualTo("2026/12/13/a.txt");
        assertThat(Files.readString(root.resolve(path))).isEqualTo("안녕");
        assertThat(storage.load(path).getContentAsByteArray()).isEqualTo("안녕".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("삭제하면 파일이 사라지고, 없는 파일 삭제는 무시한다")
    void delete() {
        String path = storage.store(new ByteArrayInputStream(new byte[] {1}), "b.txt");

        storage.delete(path);
        storage.delete(path);

        assertThat(root.resolve(path)).doesNotExist();
        assertThatThrownBy(() -> storage.load(path)).isInstanceOf(FileStorageException.class);
    }

    @Test
    @DisplayName("저장소의 모든 파일을 상대 경로로 나열한다")
    void listAll() {
        storage.store(new ByteArrayInputStream(new byte[] {1}), "a.txt");
        storage.store(new ByteArrayInputStream(new byte[] {1}), "b.txt");

        try (var files = storage.listAll()) {
            assertThat(files.map(FileStorage.StoredFile::path))
                    .containsExactlyInAnyOrder("2026/12/13/a.txt", "2026/12/13/b.txt");
        }
    }

    @Test
    @DisplayName("저장 폴더 밖의 경로(../)는 거부한다")
    void pathTraversal() {
        assertThatThrownBy(() -> storage.load("../../etc/passwd")).isInstanceOf(FileStorageException.class);
        assertThatThrownBy(() -> storage.store(new ByteArrayInputStream(new byte[] {1}), "../../evil.txt"))
                .isInstanceOf(FileStorageException.class);
    }

    @Test
    @DisplayName("허용 확장자는 대소문자를 구분하지 않는다")
    void allowedExtensions() {
        FileProperties properties = new FileProperties(null, List.of("PNG", "pdf"), null);

        assertThat(properties.storagePath()).isEqualTo("./uploads");
        assertThat(properties.isAllowed("png")).isTrue();
        assertThat(properties.isAllowed("PDF")).isTrue();
        assertThat(properties.isAllowed("exe")).isFalse();
        assertThat(properties.isAllowed(null)).isFalse();
    }
}
