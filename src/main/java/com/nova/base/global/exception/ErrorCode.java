package com.nova.base.global.exception;

import org.springframework.http.HttpStatus;

/**
 * 에러 코드 규약. 도메인마다 이 인터페이스를 구현한 enum 을 만든다.
 * (예: CommonErrorCode, MemberErrorCode)
 */
public interface ErrorCode {

    HttpStatus getStatus();

    String getCode();

    String getMessage();
}
