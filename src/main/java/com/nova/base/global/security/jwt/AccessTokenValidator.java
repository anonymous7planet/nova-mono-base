package com.nova.base.global.security.jwt;

import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Access Token 추가 검증 규칙.
 * <p>
 * 이 인터페이스를 구현한 빈은 기본 검증(서명·만료·발급자) 뒤에 자동으로 실행된다.
 * 예: 비밀번호 변경·탈퇴로 무효화된 토큰 거부 (TokenVersionValidator).
 */
public interface AccessTokenValidator extends OAuth2TokenValidator<Jwt> {}
