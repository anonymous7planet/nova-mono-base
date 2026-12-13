package com.nova.base.global.file;

/** 파일 저장소 입출력 실패 (디스크 오류, 잘못된 경로 등) */
public class FileStorageException extends RuntimeException {

    public FileStorageException(String message) {
        super(message);
    }

    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
