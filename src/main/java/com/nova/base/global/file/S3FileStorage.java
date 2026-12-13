package com.nova.base.global.file;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * S3(또는 S3 호환 저장소) 파일 저장소 (app.file.storage-type=s3).
 * <ul>
 *     <li>객체 키: {prefix}yyyy/MM/dd/{저장 이름}. DB 에는 prefix 를 뺀 경로를 저장 (로컬과 같은 형식)</li>
 *     <li>올릴 때 크기를 알아야 해서 임시 파일에 한 번 받은 뒤 올린다 (메모리 절약)</li>
 *     <li>내려받기는 S3 스트림을 그대로 넘긴다 (응답이 끝나면 스프링이 닫음)</li>
 * </ul>
 */
@Slf4j
public class S3FileStorage implements FileStorage {

    private final S3Client s3Client;
    private final S3StorageProperties properties;
    private final Clock clock;

    public S3FileStorage(S3Client s3Client, S3StorageProperties properties, Clock clock) {
        this.s3Client = s3Client;
        this.properties = properties;
        this.clock = clock;
        log.info("파일 저장소: S3 bucket={}, prefix='{}'", properties.bucket(), properties.prefix());
    }

    @Override
    public String store(InputStream content, String storedName) {
        String relative = StoredPaths.newPath(storedName, clock);
        Path temp = null;
        try (content) {
            temp = Files.createTempFile("nova-upload-", ".tmp");
            Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(key(relative))
                            .build(),
                    RequestBody.fromFile(temp));
            return relative;
        } catch (IOException | SdkException e) {
            throw new FileStorageException("파일을 저장하지 못했습니다: " + relative, e);
        } finally {
            deleteQuietly(temp);
        }
    }

    @Override
    public Resource load(String storedPath) {
        try {
            return new InputStreamResource(s3Client.getObject(GetObjectRequest.builder()
                    .bucket(properties.bucket())
                    .key(key(storedPath))
                    .build()));
        } catch (NoSuchKeyException e) {
            throw new FileStorageException("파일이 없습니다: " + storedPath, e);
        } catch (SdkException e) {
            throw new FileStorageException("파일을 읽지 못했습니다: " + storedPath, e);
        }
    }

    @Override
    public void delete(String storedPath) {
        try {
            // S3 는 없는 키를 지워도 성공
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(properties.bucket())
                    .key(key(storedPath))
                    .build());
        } catch (SdkException e) {
            throw new FileStorageException("파일을 지우지 못했습니다: " + storedPath, e);
        }
    }

    @Override
    public Stream<StoredFile> listAll() {
        try {
            String prefix = properties.prefix();
            return s3Client
                    .listObjectsV2Paginator(ListObjectsV2Request.builder()
                            .bucket(properties.bucket())
                            .prefix(prefix)
                            .build())
                    .contents()
                    .stream()
                    .filter(o -> !o.key().endsWith("/"))
                    .map(o -> new StoredFile(o.key().substring(prefix.length()), o.lastModified()));
        } catch (SdkException e) {
            throw new FileStorageException("파일 목록을 읽지 못했습니다.", e);
        }
    }

    private String key(String storedPath) {
        return properties.prefix() + StoredPaths.verify(storedPath);
    }

    private static void deleteQuietly(Path temp) {
        if (temp == null) {
            return;
        }
        try {
            Files.deleteIfExists(temp);
        } catch (IOException e) {
            log.warn("임시 파일 삭제 실패: {}", temp, e);
        }
    }
}
