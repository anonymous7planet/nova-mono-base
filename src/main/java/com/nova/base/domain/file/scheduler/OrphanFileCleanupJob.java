package com.nova.base.domain.file.scheduler;

import com.nova.base.domain.file.repository.UploadFileRepository;
import com.nova.base.global.file.FileProperties;
import com.nova.base.global.file.FileStorage;
import com.nova.base.global.file.FileStorage.StoredFile;
import com.nova.base.global.file.FileStorageException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 고아 파일 정리 (기본: 매일 04:30).
 * <p>
 * 저장소에는 있는데 DB(upload_file)에는 없는 파일을 지운다.
 * (파일 삭제 실패, 서버가 업로드 도중 꺼짐 등으로 생김)
 * 방금 올라와 아직 DB 에 저장되기 전인 파일을 지우지 않도록, 유예 시간보다 오래된 파일만 본다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrphanFileCleanupJob {

    private final FileStorage fileStorage;
    private final UploadFileRepository uploadFileRepository;
    private final FileProperties fileProperties;
    private final Clock clock;

    @Scheduled(cron = "${app.file.orphan-cleanup-cron:0 30 4 * * *}", zone = "Asia/Seoul")
    public int cleanup() {
        Instant threshold = clock.instant().minus(fileProperties.orphanGracePeriod());
        List<String> orphans;
        try (Stream<StoredFile> files = fileStorage.listAll()) {
            orphans = files.filter(file -> file.lastModified().isBefore(threshold))
                    .map(StoredFile::path)
                    .filter(path -> !uploadFileRepository.existsByStoredPath(path))
                    .toList();
        }

        int deleted = 0;
        for (String path : orphans) {
            try {
                fileStorage.delete(path);
                deleted++;
            } catch (FileStorageException e) {
                log.warn("고아 파일 삭제 실패: {}", path, e);
            }
        }
        log.info("고아 파일 {}건 삭제", deleted);
        return deleted;
    }
}
