package com.nova.base.global.exception;

/**
 * 이미 존재하는 데이터와 중복될 때 (409).
 * <p>
 * 도메인 ErrorCode 를 넘기면 그 코드로, 생략하면 CommonErrorCode.DUPLICATE_RESOURCE 로 응답한다.
 */
public class DuplicateException extends BusinessException {

    public DuplicateException() {
        super(CommonErrorCode.DUPLICATE_RESOURCE);
    }

    public DuplicateException(ErrorCode errorCode) {
        super(errorCode);
    }

    public DuplicateException(ErrorCode errorCode, String detailMessage) {
        super(errorCode, detailMessage);
    }
}
