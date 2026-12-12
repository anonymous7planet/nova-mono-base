package com.nova.base.global.exception;

/**
 * 인증되지 않은 요청일 때 (401).
 * <p>
 * 도메인 ErrorCode 를 넘기면 그 코드로, 생략하면 CommonErrorCode.UNAUTHORIZED 로 응답한다.
 */
public class UnauthorizedException extends BusinessException {

    public UnauthorizedException() {
        super(CommonErrorCode.UNAUTHORIZED);
    }

    public UnauthorizedException(ErrorCode errorCode) {
        super(errorCode);
    }

    public UnauthorizedException(ErrorCode errorCode, String detailMessage) {
        super(errorCode, detailMessage);
    }
}
