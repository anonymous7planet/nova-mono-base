package com.nova.base.domain.file.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.base.domain.file.entity.UploadFile;
import com.nova.base.domain.file.repository.UploadFileRepository;
import com.nova.base.global.file.FileStorage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class OrphanFileCleanupJobTest {

    @TempDir
    static Path storage;

    @DynamicPropertySource
    static void storagePath(DynamicPropertyRegistry registry) {
        registry.add("app.file.storage-path", storage::toString);
    }

    @Autowired
    OrphanFileCleanupJob job;

    @Autowired
    FileStorage fileStorage;

    @Autowired
    UploadFileRepository uploadFileRepository;

    private String store(String name, Instant lastModified) throws Exception {
        String path = fileStorage.store(new ByteArrayInputStream(new byte[] {1}), name);
        Files.setLastModifiedTime(storage.resolve(path), FileTime.from(lastModified));
        return path;
    }

    @Test
    @DisplayName("DB 에 없고 유예 시간(1일)이 지난 파일만 지운다")
    void deletesOnlyOldOrphans() throws Exception {
        Instant twoDaysAgo = Instant.now().minus(2, ChronoUnit.DAYS);
        String registered = store("registered.txt", twoDaysAgo);
        uploadFileRepository.save(new UploadFile(UUID.randomUUID(), "r.txt", registered, "text/plain", 1));
        String oldOrphan = store("old-orphan.txt", twoDaysAgo);
        String newOrphan = store("new-orphan.txt", Instant.now());

        int deleted = job.cleanup();

        assertThat(deleted).isEqualTo(1);
        assertThat(storage.resolve(oldOrphan)).doesNotExist();
        assertThat(storage.resolve(registered)).exists();
        assertThat(storage.resolve(newOrphan)).exists(); // 업로드 중일 수 있어 남김
    }
}
