package com.nova.base.global.exception;

/**
 * 권한이 없는 요청일 때 (403).
 * <p>
 * 도메인 ErrorCode 를 넘기면 그 코드로, 생략하면 CommonErrorCode.FORBIDDEN 로 응답한다.
 */
public class ForbiddenException extends BusinessException {

    public ForbiddenException() {
        super(CommonErrorCode.FORBIDDEN);
    }

    public ForbiddenException(ErrorCode errorCode) {
        super(errorCode);
    }

    public ForbiddenException(ErrorCode errorCode, String detailMessage) {
        super(errorCode, detailMessage);
    }
}
