package com.nova.base.global.exception;

/**
 * 조회 대상이 없을 때 (404).
 * <p>
 * 도메인 ErrorCode 를 넘기면 그 코드로, 생략하면 CommonErrorCode.RESOURCE_NOT_FOUND 로 응답한다.
 */
public class NotFoundException extends BusinessException {

    public NotFoundException() {
        super(CommonErrorCode.RESOURCE_NOT_FOUND);
    }

    public NotFoundException(ErrorCode errorCode) {
        super(errorCode);
    }

    public NotFoundException(ErrorCode errorCode, String detailMessage) {
        super(errorCode, detailMessage);
    }
}
