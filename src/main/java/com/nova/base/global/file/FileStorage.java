package com.nova.base.global.file;

import java.io.InputStream;
import java.time.Instant;
import java.util.stream.Stream;
import org.springframework.core.io.Resource;

/**
 * 파일 저장소. app.file.storage-type 으로 고른다.
 * <ul>
 *     <li>local (기본): 로컬 디스크 ({@link LocalFileStorage})</li>
 *     <li>s3: AWS S3 또는 S3 호환 저장소 ({@link S3FileStorage})</li>
 * </ul>
 * 다른 저장소가 필요하면 이 인터페이스의 구현만 새로 만들면 된다.
 */
public interface FileStorage {

    /**
     * 파일을 저장한다.
     *
     * @param content    파일 내용
     * @param storedName 저장할 파일 이름 (중복되지 않게 UUID 기반으로 만든 이름)
     * @return 저장소 안의 상대 경로 (조회·삭제에 사용)
     */
    String store(InputStream content, String storedName);

    /** 상대 경로의 파일을 읽는다. 없으면 FileStorageException */
    Resource load(String storedPath);

    /** 상대 경로의 파일을 지운다. 이미 없으면 무시 */
    void delete(String storedPath);

    /** 저장소의 모든 파일 (정리 작업용). 사용 후 close 해야 한다 (try-with-resources) */
    Stream<StoredFile> listAll();

    /** 저장된 파일 한 개의 정보 */
    record StoredFile(String path, Instant lastModified) {}
}
