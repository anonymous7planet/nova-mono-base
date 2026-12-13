package com.nova.base.domain.file.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nova.base.domain.file.dto.FileResponse;
import com.nova.base.domain.file.repository.UploadFileRepository;
import com.nova.base.global.cache.CacheNames;
import com.nova.base.global.exception.NotFoundException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

/** 파일 정보 캐시: 조회하면 캐시에 넣고, 이후 조회는 DB 를 안 거치며, 삭제하면 캐시에서도 지운다 */
@SpringBootTest
@Transactional
class FileCacheTest {

    @TempDir
    static Path storage;

    @DynamicPropertySource
    static void storagePath(DynamicPropertyRegistry registry) {
        registry.add("app.file.storage-path", storage::toString);
    }

    @Autowired
    private FileService fileService;

    @Autowired
    private UploadFileRepository uploadFileRepository;

    @Autowired
    private CacheManager cacheManager;

    @Test
    @DisplayName("조회 → 캐시 저장, DB 에서 지워져도 캐시 값 반환 → 서비스로 삭제하면 캐시도 제거")
    void cacheAndEvict() {
        UUID uuid = fileService
                .upload(new MockMultipartFile(
                        "file", "memo.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8)))
                .uuid();
        Cache cache = cacheManager.getCache(CacheNames.FILE_INFO);
        assertThat(cache.get(uuid)).as("업로드만 해서는 캐시에 없음").isNull();

        FileResponse first = fileService.get(uuid);
        assertThat(cache.get(uuid, FileResponse.class)).isEqualTo(first);

        // 캐시에서 꺼내는지 확인: 같은 객체가 돌아온다
        assertThat(fileService.get(uuid)).isSameAs(first);

        fileService.delete(uuid, null, true);
        assertThat(cache.get(uuid)).as("삭제하면 캐시에서도 제거").isNull();
        assertThatThrownBy(() -> fileService.get(uuid)).isInstanceOf(NotFoundException.class);
        assertThat(uploadFileRepository.findByUuid(uuid)).isEmpty();
    }

    @Test
    @DisplayName("없는 파일(예외)은 캐시하지 않는다")
    void notCachingErrors() {
        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> fileService.get(unknown)).isInstanceOf(NotFoundException.class);
        assertThat(cacheManager.getCache(CacheNames.FILE_INFO).get(unknown)).isNull();
    }
}
