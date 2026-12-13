package com.nova.base.global.file;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * 로컬 디스크 파일 저장소 (기본, app.file.storage-type=local).
 * <p>
 * 날짜별 폴더(yyyy/MM/dd)에 저장해 한 폴더에 파일이 너무 많이 쌓이지 않게 한다.
 * 저장 폴더 밖의 경로(../ 등)는 거부한다.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.file", name = "storage-type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private final Path root;
    private final Clock clock;

    public LocalFileStorage(FileProperties properties, Clock clock) {
        this.root = Path.of(properties.storagePath()).toAbsolutePath().normalize();
        this.clock = clock;
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new FileStorageException("파일 저장 폴더를 만들 수 없습니다: " + root, e);
        }
        log.info("파일 저장 폴더: {}", root);
    }

    @Override
    public String store(InputStream content, String storedName) {
        String relative = StoredPaths.newPath(storedName, clock);
        Path target = resolve(relative);
        try (content) {
            Files.createDirectories(target.getParent());
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
            return relative;
        } catch (IOException e) {
            throw new FileStorageException("파일을 저장하지 못했습니다: " + relative, e);
        }
    }

    @Override
    public Resource load(String storedPath) {
        Path path = resolve(storedPath);
        if (!Files.isReadable(path)) {
            throw new FileStorageException("파일이 없습니다: " + storedPath);
        }
        return new PathResource(path);
    }

    @Override
    public void delete(String storedPath) {
        try {
            Files.deleteIfExists(resolve(storedPath));
        } catch (IOException e) {
            throw new FileStorageException("파일을 지우지 못했습니다: " + storedPath, e);
        }
    }

    @Override
    public Stream<StoredFile> listAll() {
        try {
            return Files.walk(root).filter(Files::isRegularFile).map(this::toStoredFile);
        } catch (IOException e) {
            throw new FileStorageException("파일 목록을 읽지 못했습니다.", e);
        }
    }

    private StoredFile toStoredFile(Path path) {
        try {
            String relative = root.relativize(path).toString().replace('\\', '/');
            return new StoredFile(relative, Files.getLastModifiedTime(path).toInstant());
        } catch (IOException e) {
            throw new FileStorageException("파일 정보를 읽지 못했습니다: " + path, e);
        }
    }

    /** 저장 폴더 안의 경로인지 확인 (경로 조작 공격 방지) */
    private Path resolve(String relative) {
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root)) {
            throw new FileStorageException("저장 폴더 밖의 경로입니다: " + relative);
        }
        return path;
    }
}
