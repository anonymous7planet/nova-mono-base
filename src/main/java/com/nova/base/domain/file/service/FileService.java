package com.nova.base.domain.file.service;

import com.nova.base.domain.file.dto.FileDownload;
import com.nova.base.domain.file.dto.FileResponse;
import com.nova.base.domain.file.entity.UploadFile;
import com.nova.base.domain.file.exception.FileErrorCode;
import com.nova.base.domain.file.repository.UploadFileRepository;
import com.nova.base.global.cache.CacheNames;
import com.nova.base.global.exception.BusinessException;
import com.nova.base.global.exception.ForbiddenException;
import com.nova.base.global.exception.InvalidValueException;
import com.nova.base.global.exception.NotFoundException;
import com.nova.base.global.file.FileProperties;
import com.nova.base.global.file.FileStorage;
import com.nova.base.global.file.FileStorageException;
import com.nova.base.global.file.FileTypeDetector;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 파일 업로드 · 내려받기 · 삭제.
 * <ol>
 *     <li>검사: 빈 파일, 파일 이름, 허용 확장자, 실제 내용 형식 (크기는 spring.servlet.multipart 설정이 막음)</li>
 *     <li>저장: 이름은 UUID 로 바꿔 저장 (원래 이름은 DB 에만) → 덮어쓰기·경로 조작 방지</li>
 *     <li>DB 와 파일을 맞춤: DB 저장이 롤백되면 올린 파일도 지우고, 삭제는 DB 커밋 후에 파일을 지운다</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FileService {

    private static final int MAX_NAME_LENGTH = 255;

    private final UploadFileRepository uploadFileRepository;
    private final FileStorage fileStorage;
    private final FileProperties fileProperties;
    private final FileTypeDetector fileTypeDetector;

    @Transactional
    public FileResponse upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidValueException(FileErrorCode.EMPTY_FILE);
        }
        String originalName = cleanFileName(file.getOriginalFilename());
        String extension = StringUtils.getFilenameExtension(originalName);
        if (!fileProperties.isAllowed(extension)) {
            throw new InvalidValueException(
                    FileErrorCode.EXTENSION_NOT_ALLOWED,
                    "업로드할 수 없는 파일 형식입니다. (가능: " + String.join(", ", fileProperties.allowedExtensions()) + ")");
        }

        // 파일 앞부분(매직 넘버)으로 실제 형식을 확인 → 확장자만 바꾼 파일 차단
        String contentType = verifyContent(file, originalName);

        UUID uuid = UUID.randomUUID();
        String storedPath = store(file, uuid + "." + extension.toLowerCase(Locale.ROOT));
        deleteFileIfRolledBack(storedPath);

        UploadFile saved =
                uploadFileRepository.save(new UploadFile(uuid, originalName, storedPath, contentType, file.getSize()));
        return FileResponse.from(saved);
    }

    /** 파일 정보는 업로드 후 바뀌지 않으므로 캐시한다 (삭제 시 제거) */
    @Cacheable(cacheNames = CacheNames.FILE_INFO, key = "#uuid")
    public FileResponse get(UUID uuid) {
        return FileResponse.from(findFile(uuid));
    }

    public FileDownload download(UUID uuid) {
        UploadFile file = findFile(uuid);
        try {
            return new FileDownload(
                    fileStorage.load(file.getStoredPath()),
                    file.getOriginalName(),
                    file.getContentType(),
                    file.getSize());
        } catch (FileStorageException e) {
            log.error("DB 에는 있지만 저장소에 없는 파일: uuid={}, path={}", uuid, file.getStoredPath(), e);
            throw new NotFoundException(FileErrorCode.FILE_NOT_FOUND);
        }
    }

    /** 올린 본인 또는 관리자만 삭제 */
    @Transactional
    @CacheEvict(cacheNames = CacheNames.FILE_INFO, key = "#uuid")
    public void delete(UUID uuid, UUID requesterUuid, boolean admin) {
        UploadFile file = findFile(uuid);
        if (!admin && !file.isUploadedBy(requesterUuid)) {
            throw new ForbiddenException(FileErrorCode.NOT_FILE_OWNER);
        }
        uploadFileRepository.delete(file);
        deleteFileAfterCommit(file.getStoredPath());
    }

    private UploadFile findFile(UUID uuid) {
        return uploadFileRepository
                .findByUuid(uuid)
                .orElseThrow(() -> new NotFoundException(FileErrorCode.FILE_NOT_FOUND));
    }

    private String verifyContent(MultipartFile file, String originalName) {
        try {
            return fileTypeDetector.verify(file.getInputStream(), originalName);
        } catch (FileTypeDetector.FileTypeMismatchException e) {
            log.warn("[파일 형식 불일치] {}", e.getMessage());
            throw new InvalidValueException(FileErrorCode.CONTENT_MISMATCH);
        } catch (IOException e) {
            log.error("파일 형식 확인 실패: {}", originalName, e);
            throw new BusinessException(FileErrorCode.STORAGE_ERROR);
        }
    }

    private String store(MultipartFile file, String storedName) {
        try {
            return fileStorage.store(file.getInputStream(), storedName);
        } catch (IOException | FileStorageException e) {
            log.error("파일 저장 실패: {}", storedName, e);
            throw new BusinessException(FileErrorCode.STORAGE_ERROR);
        }
    }

    /** 경로를 뺀 파일 이름만 남기고, 비었거나 이상한 이름은 거부 */
    static String cleanFileName(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            throw new InvalidValueException(FileErrorCode.INVALID_FILE_NAME);
        }
        String name = originalFilename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        boolean hasControlChar = name.chars().anyMatch(Character::isISOControl);
        if (name.isEmpty()
                || name.equals(".")
                || name.equals("..")
                || hasControlChar
                || name.length() > MAX_NAME_LENGTH) {
            throw new InvalidValueException(FileErrorCode.INVALID_FILE_NAME);
        }
        return name;
    }

    private void deleteFileIfRolledBack(String storedPath) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        deleteQuietly(storedPath);
                    }
                }
            });
        }
    }

    private void deleteFileAfterCommit(String storedPath) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteQuietly(storedPath);
                }
            });
        } else {
            deleteQuietly(storedPath);
        }
    }

    private void deleteQuietly(String storedPath) {
        try {
            fileStorage.delete(storedPath);
        } catch (FileStorageException e) {
            log.warn("파일 삭제 실패 (나중에 정리 필요): {}", storedPath, e);
        }
    }
}
