package com.nova.base.domain.file.exception;

import com.nova.base.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/** 파일 도메인 에러 코드 (F로 시작) */
@Getter
@RequiredArgsConstructor
public enum FileErrorCode implements ErrorCode {
    EMPTY_FILE(HttpStatus.BAD_REQUEST, "F001", "빈 파일은 업로드할 수 없습니다."),
    EXTENSION_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "F002", "업로드할 수 없는 파일 형식입니다."),
    INVALID_FILE_NAME(HttpStatus.BAD_REQUEST, "F003", "파일 이름이 올바르지 않습니다."),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "F004", "파일을 찾을 수 없습니다."),
    STORAGE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "F005", "파일을 처리하는 중 오류가 발생했습니다."),
    NOT_FILE_OWNER(HttpStatus.FORBIDDEN, "F006", "본인이 올린 파일만 삭제할 수 있습니다."),
    CONTENT_MISMATCH(HttpStatus.BAD_REQUEST, "F007", "파일 내용이 확장자와 맞지 않습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
