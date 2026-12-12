package com.nova.base.global.security.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;

/**
 * JWT 발급(Encoder)·검증(Decoder) 설정. Spring Security 표준(OAuth2 Resource Server) 방식.
 * <p>
 * 토큰 검증 필터(BearerTokenAuthenticationFilter)는 스프링이 제공하므로 직접 만들지 않는다.
 * 서명은 HS256(대칭키). 여러 서비스가 검증해야 하면 RS256(공개키) 으로 바꾸는 것을 권장.
 */
@Slf4j
@Configuration
public class JwtConfig {

    /** 토큰 안 권한 목록 클레임 이름 */
    public static final String ROLES_CLAIM = "roles";
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtProperties properties;
    private final SecretKey secretKey;

    public JwtConfig(JwtProperties properties) {
        this.properties = properties;
        this.secretKey = new SecretKeySpec(resolveSecret(properties.secret()), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // 기본 검증(만료시간 등) + 발급자(iss) 검증
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()));
        decoder.setJwtValidator(validator);
        return decoder;
    }

    /** 토큰의 roles 클레임(["ADMIN"]) → 스프링 권한(ROLE_ADMIN) 으로 변환 */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(ROLES_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    private static byte[] resolveSecret(String secret) {
        if (!StringUtils.hasText(secret)) {
            log.warn("app.jwt.secret 이 비어 있어 임시 서명 키를 생성합니다. 재시작하면 기존 토큰은 무효가 됩니다. (로컬 전용)");
            byte[] random = new byte[MIN_SECRET_BYTES];
            new SecureRandom().nextBytes(random);
            return random;
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("app.jwt.secret 은 Base64 문자열이어야 합니다.", e);
        }
        if (decoded.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("app.jwt.secret 은 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다.");
        }
        return decoded;
    }
}
