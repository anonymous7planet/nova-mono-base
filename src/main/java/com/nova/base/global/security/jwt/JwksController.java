package com.nova.base.global.security.jwt;

import com.nimbusds.jose.jwk.JWKSet;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

/**
 * 공개키 제공 (JWKS, RFC 7517 표준 형식).
 * <p>
 * 다른 서비스는 아래 설정만으로 이 서비스가 발급한 토큰을 검증할 수 있다.
 * <pre>
 * spring.security.oauth2.resourceserver.jwt.jwk-set-uri: http://{이 서비스}/.well-known/jwks.json
 * </pre>
 * 표준 형식을 지켜야 하므로 공통 응답(ApiResponse)으로 감싸지 않는다.
 */
@Tag(name = "인증", description = "로그인 · 토큰 재발급 · 로그아웃")
@RestController
@RequiredArgsConstructor
public class JwksController {

    private final JWKSet publicJwkSet;

    @Operation(summary = "JWT 공개키(JWKS)", description = "다른 서비스가 토큰을 검증할 때 사용하는 공개키 목록")
    @SecurityRequirements
    @GetMapping("/.well-known/jwks.json")
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(publicJwkSet.toJSONObject(true));
    }
}
