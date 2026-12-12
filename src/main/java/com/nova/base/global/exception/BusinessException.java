package com.nova.base.global.exception;

import lombok.Getter;

/**
 * 사용자정의 예외의 최상위 클래스.
 * <p>
 * 비즈니스 규칙 위반 시 이 예외(또는 하위 예외)를 던지면
 * GlobalExceptionHandler 가 ErrorCode 에 맞는 HTTP 상태와 공통 응답으로 바꿔 준다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final transient ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /** 기본 메시지 대신 상세 메시지를 응답에 내려줄 때 사용 */
    public BusinessException(ErrorCode errorCode, String detailMessage) {
        super(detailMessage);
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String detailMessage, Throwable cause) {
        super(detailMessage, cause);
        this.errorCode = errorCode;
    }
}
