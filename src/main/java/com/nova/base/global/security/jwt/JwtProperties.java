package com.nova.base.global.security.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * JWT 설정값 (application.yml 의 app.jwt.*).
 *
 * @param issuer          토큰 발급자 (iss 클레임). 검증 시 이 값과 다르면 거부
 * @param secret          서명 키 (Base64, 32바이트 이상). 비어 있으면 실행 때마다 임시 키 생성(로컬 전용)
 * @param accessTokenTtl  Access Token 유효시간 (예: 30m)
 * @param refreshTokenTtl Refresh Token 유효시간 (예: 14d)
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String issuer,
        String secret,
        Duration accessTokenTtl,
        Duration refreshTokenTtl
) {
    public JwtProperties {
        issuer = issuer == null || issuer.isBlank() ? "nova-mono-base" : issuer;
        accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(30) : accessTokenTtl;
        refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(14) : refreshTokenTtl;
    }
}
