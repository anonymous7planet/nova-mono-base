package com.nova.base.global.exception;

/**
 * 값이 비즈니스 규칙에 맞지 않을 때 (400).
 * <p>
 * 도메인 ErrorCode 를 넘기면 그 코드로, 생략하면 CommonErrorCode.INVALID_INPUT 로 응답한다.
 */
public class InvalidValueException extends BusinessException {

    public InvalidValueException() {
        super(CommonErrorCode.INVALID_INPUT);
    }

    public InvalidValueException(ErrorCode errorCode) {
        super(errorCode);
    }

    public InvalidValueException(ErrorCode errorCode, String detailMessage) {
        super(errorCode, detailMessage);
    }
}
