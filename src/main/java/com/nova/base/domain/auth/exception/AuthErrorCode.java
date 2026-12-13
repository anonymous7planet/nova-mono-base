package com.nova.base.domain.auth.exception;

import com.nova.base.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/** 인증 도메인 에러 코드 (A로 시작) */
@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "A001", "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "A002", "유효하지 않은 리프레시 토큰입니다."),
    EXPIRED_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "A003", "만료된 리프레시 토큰입니다. 다시 로그인해 주세요."),
    INACTIVE_MEMBER(HttpStatus.FORBIDDEN, "A004", "비활성화된 회원입니다."),
    LOGIN_LOCKED(HttpStatus.LOCKED, "A005", "로그인 실패가 너무 많아 잠시 잠겼습니다. 잠시 후 다시 시도해 주세요."),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "A006", "현재 비밀번호가 올바르지 않습니다."),
    SAME_PASSWORD(HttpStatus.BAD_REQUEST, "A007", "새 비밀번호가 현재 비밀번호와 같습니다."),
    INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "A008", "유효하지 않은 비밀번호 재설정 링크입니다. 다시 요청해 주세요."),
    EXPIRED_RESET_TOKEN(HttpStatus.BAD_REQUEST, "A009", "비밀번호 재설정 링크가 만료되었습니다. 다시 요청해 주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
