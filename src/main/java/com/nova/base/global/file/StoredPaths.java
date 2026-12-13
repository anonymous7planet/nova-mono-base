package com.nova.base.global.file;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 저장 경로 규칙 (로컬·S3 공통): yyyy/MM/dd/{저장 이름} */
final class StoredPaths {

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private StoredPaths() {}

    /** 오늘 날짜 폴더 아래 새 경로. 저장 이름에 경로 문자가 있으면 거부 (경로 조작 방지) */
    static String newPath(String storedName, Clock clock) {
        if (storedName == null
                || storedName.isBlank()
                || storedName.contains("/")
                || storedName.contains("\\")
                || storedName.contains("..")) {
            throw new FileStorageException("저장 이름에 경로를 넣을 수 없습니다: " + storedName);
        }
        return LocalDate.now(clock).format(DATE_DIR) + "/" + storedName;
    }

    /** DB 에 저장된 경로 검사: 절대 경로·상위 폴더(..)·역슬래시 거부 */
    static String verify(String storedPath) {
        if (storedPath == null
                || storedPath.isBlank()
                || storedPath.startsWith("/")
                || storedPath.contains("\\")
                || storedPath.contains("..")) {
            throw new FileStorageException("올바르지 않은 저장 경로입니다: " + storedPath);
        }
        return storedPath;
    }
}
