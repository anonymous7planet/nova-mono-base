package com.nova.base.global.security.jwt;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JWT 발급·검증 단위 테스트 (스프링 컨텍스트 없이 설정 클래스를 직접 생성).
 */
class JwtTokenProviderTest {

    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    private static JwtProperties props(String issuer) {
        return new JwtProperties(issuer, SECRET, Duration.ofMinutes(30), Duration.ofDays(14));
    }

    private static JwtTokenProvider provider(JwtConfig config, JwtProperties props, Clock clock) {
        return new JwtTokenProvider(config.jwtEncoder(), props, clock);
    }

    @Test
    @DisplayName("발급한 토큰을 검증하면 sub·email·roles·iss 가 들어 있다")
    void createAndDecode() {
        JwtProperties props = props("nova");
        JwtConfig config = new JwtConfig(props);
        String token = provider(config, props, Clock.systemUTC())
                .createAccessToken("member-uuid", "hong@nova.com", List.of("USER"));

        Jwt jwt = config.jwtDecoder().decode(token);

        assertThat(jwt.getSubject()).isEqualTo("member-uuid");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("hong@nova.com");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("USER");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("nova");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    @DisplayName("만료된 토큰은 거부된다")
    void expired() {
        JwtProperties props = props("nova");
        JwtConfig config = new JwtConfig(props);
        Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
        String token = provider(config, props, past).createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        JwtDecoder decoder = config.jwtDecoder();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    @DisplayName("발급자(iss)가 다르면 거부된다")
    void wrongIssuer() {
        JwtProperties otherProps = props("other-service");
        JwtConfig sameKeyOtherIssuer = new JwtConfig(otherProps);
        String token = provider(sameKeyOtherIssuer, otherProps, Clock.systemUTC())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        JwtDecoder decoder = new JwtConfig(props("nova")).jwtDecoder();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰은 거부된다")
    void wrongKey() {
        JwtProperties props = props("nova");
        String token = provider(new JwtConfig(props), props, Clock.systemUTC())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        JwtProperties otherKey = new JwtProperties("nova",
                Base64.getEncoder().encodeToString("ffffffffffffffffffffffffffffffff".getBytes()), null, null);
        JwtDecoder decoder = new JwtConfig(otherKey).jwtDecoder();

        assertThatThrownBy(() -> decoder.decode(token))
                .isInstanceOf(org.springframework.security.oauth2.jwt.BadJwtException.class);
    }

    @Test
    @DisplayName("서명 키가 32바이트보다 짧으면 시작 실패")
    void shortSecret() {
        JwtProperties props = new JwtProperties("nova", Base64.getEncoder().encodeToString("short".getBytes()), null, null);

        assertThatThrownBy(() -> new JwtConfig(props))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32바이트");
    }
}
