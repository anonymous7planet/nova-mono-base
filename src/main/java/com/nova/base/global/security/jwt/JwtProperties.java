package com.nova.base.global.security.jwt;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * JWT 설정값 (application.yml 의 app.jwt.*).
 *
 * @param issuer                         토큰 발급자 (iss 클레임). 검증 시 이 값과 다르면 거부
 * @param privateKeyLocation             서명용 개인키 PEM 위치 (PKCS#8, 예: file:/secrets/jwt-private.pem)
 * @param publicKeyLocation              검증용 공개키 PEM 위치 (X.509, 예: file:/secrets/jwt-public.pem)
 * @param accessTokenTtl                 Access Token 유효시간 (예: 30m)
 * @param refreshTokenTtl                Refresh Token 유효시간 (예: 14d)
 * @param additionalPublicKeyLocations   서명 키 외에 추가로 인정할 공개키 PEM 위치들 (키 교체용).
 *                                       교체 전에는 새 키를, 교체 후에는 옛 키를 넣어 둔다. 검증·JWKS 에만 쓰고 서명에는 안 씀
 *                                       <p>
 *                                       키 위치를 둘 다 비우면 실행 때마다 임시 키를 생성한다 (로컬 전용).
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String issuer,
        String privateKeyLocation,
        String publicKeyLocation,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        List<String> additionalPublicKeyLocations) {
    public JwtProperties {
        issuer = issuer == null || issuer.isBlank() ? "nova-mono-base" : issuer;
        accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(30) : accessTokenTtl;
        refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(14) : refreshTokenTtl;
        additionalPublicKeyLocations = additionalPublicKeyLocations == null
                ? List.of()
                : additionalPublicKeyLocations.stream()
                        .filter(StringUtils::hasText)
                        .map(String::trim)
                        .distinct()
                        .toList();
    }
}
