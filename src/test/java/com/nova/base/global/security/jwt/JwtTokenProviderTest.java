package com.nova.base.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;

/**
 * JWT(RS256) 발급·검증 단위 테스트 (스프링 컨텍스트 없이 설정 클래스를 직접 생성).
 */
class JwtTokenProviderTest {

    @TempDir
    Path tempDir;

    private static JwtProperties props(String issuer, String privateLocation, String publicLocation) {
        return new JwtProperties(
                issuer, privateLocation, publicLocation, Duration.ofMinutes(30), Duration.ofDays(14), null);
    }

    /** 임시 키 (위치 미지정) */
    private static JwtProperties props(String issuer) {
        return props(issuer, null, null);
    }

    private static JwtTokenProvider provider(JwtConfig config, JwtProperties props, Clock clock) {
        return new JwtTokenProvider(config.jwtEncoder(), props, clock, config.jwtKeyId());
    }

    private static KeyPair newKeyPair(int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }

    private String writePem(String fileName, String type, byte[] der) throws Exception {
        String pem = "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der)
                + "\n-----END " + type + "-----\n";
        Path file = tempDir.resolve(fileName);
        Files.writeString(file, pem);
        return "file:" + file.toAbsolutePath();
    }

    @Test
    @DisplayName("추가 클레임(예: 토큰 버전 ver)을 넣을 수 있다")
    void extraClaims() {
        JwtProperties props = props("nova");
        JwtConfig config = new JwtConfig(props);
        String token = provider(config, props, Clock.systemUTC())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"), Map.of("ver", 3));

        assertThat(config.jwtDecoder(List.of()).decode(token).<Long>getClaim("ver"))
                .isEqualTo(3L);
    }

    @Test
    @DisplayName("발급한 토큰을 검증하면 sub·email·roles·iss 가 들어 있고, 헤더는 RS256 + kid")
    void createAndDecode() throws Exception {
        JwtProperties props = props("nova");
        JwtConfig config = new JwtConfig(props);
        String token = provider(config, props, Clock.systemUTC())
                .createAccessToken("member-uuid", "hong@nova.com", List.of("USER"));

        Jwt jwt = config.jwtDecoder(List.of()).decode(token);

        assertThat(jwt.getSubject()).isEqualTo("member-uuid");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("hong@nova.com");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("USER");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("nova");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(30));

        JWSObject jws = JWSObject.parse(token);
        assertThat(jws.getHeader().getAlgorithm().getName()).isEqualTo("RS256");
        assertThat(jws.getHeader().getKeyID()).isEqualTo(config.jwtKeyId().value());
    }

    @Test
    @DisplayName("PEM 파일(개인키 PKCS#8 + 공개키 X.509)로 설정하면 그 키로 서명·검증, kid 는 항상 같다")
    void loadFromPemFiles() throws Exception {
        KeyPair keyPair = newKeyPair(2048);
        String privateLocation =
                writePem("private.pem", "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        String publicLocation =
                writePem("public.pem", "PUBLIC KEY", keyPair.getPublic().getEncoded());
        JwtProperties props = props("nova", privateLocation, publicLocation);

        JwtConfig config = new JwtConfig(props);
        String token = provider(config, props, Clock.systemUTC())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        assertThat(config.jwtDecoder(List.of()).decode(token).getSubject()).isEqualTo("member-uuid");
        assertThat(new JwtConfig(props).jwtKeyId()).isEqualTo(config.jwtKeyId());
    }

    @Test
    @DisplayName("JWKS 에는 공개키만 있고 개인키 정보(d, p, q 등)는 없다")
    void publicJwkSetHasNoPrivateKey() {
        JwtConfig config = new JwtConfig(props("nova"));

        var key = config.publicJwkSet().getKeys().getFirst();

        assertThat(key.isPrivate()).isFalse();
        assertThat(key.toJSONObject())
                .containsKeys("kty", "n", "e", "kid", "alg", "use")
                .doesNotContainKeys("d", "p", "q", "dp", "dq", "qi");
    }

    @Test
    @DisplayName("공개키만 있으면 다른 곳(다른 서비스)에서도 검증할 수 있다")
    void verifyWithPublicKeyOnly() throws Exception {
        JwtProperties props = props("nova");
        JwtConfig issuer = new JwtConfig(props);
        String token = provider(issuer, props, Clock.systemUTC())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        var publicKey = issuer.publicJwkSet().getKeys().getFirst().toRSAKey().toRSAPublicKey();
        JwtDecoder otherService = org.springframework.security.oauth2.jwt.NimbusJwtDecoder.withPublicKey(publicKey)
                .build();

        assertThat(otherService.decode(token).getSubject()).isEqualTo("member-uuid");
    }

    @Test
    @DisplayName("만료된 토큰은 거부된다")
    void expired() {
        JwtProperties props = props("nova");
        JwtConfig config = new JwtConfig(props);
        Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
        String token = provider(config, props, past).createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        JwtDecoder decoder = config.jwtDecoder(List.of());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    @DisplayName("발급자(iss)가 다르면 거부된다")
    void wrongIssuer() throws Exception {
        KeyPair keyPair = newKeyPair(2048);
        String privateLocation =
                writePem("private.pem", "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        String publicLocation =
                writePem("public.pem", "PUBLIC KEY", keyPair.getPublic().getEncoded());
        JwtProperties other = props("other-service", privateLocation, publicLocation);
        String token = provider(new JwtConfig(other), other, Clock.systemUTC())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        JwtDecoder decoder = new JwtConfig(props("nova", privateLocation, publicLocation)).jwtDecoder(List.of());

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    @DisplayName("다른 개인키로 서명한 토큰은 거부된다")
    void wrongKey() {
        JwtProperties props = props("nova");
        String token = provider(new JwtConfig(props), props, Clock.systemUTC())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"));

        JwtDecoder decoder = new JwtConfig(props("nova")).jwtDecoder(List.of()); // 새 임시 키

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("개인키·공개키가 서로 다른 쌍이면 시작 실패")
    void mismatchedPair() throws Exception {
        String privateLocation =
                writePem("a.pem", "PRIVATE KEY", newKeyPair(2048).getPrivate().getEncoded());
        String publicLocation =
                writePem("b.pem", "PUBLIC KEY", newKeyPair(2048).getPublic().getEncoded());

        assertThatThrownBy(() -> new JwtConfig(props("nova", privateLocation, publicLocation)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("한 쌍이 아닙니다");
    }

    @Test
    @DisplayName("키 위치를 하나만 설정하면 시작 실패")
    void onlyOneLocation() throws Exception {
        String privateLocation =
                writePem("a.pem", "PRIVATE KEY", newKeyPair(2048).getPrivate().getEncoded());

        assertThatThrownBy(() -> new JwtConfig(props("nova", privateLocation, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("함께 설정");
    }

    @Test
    @DisplayName("키 파일이 없으면 시작 실패")
    void missingFile() {
        assertThatThrownBy(() -> new JwtConfig(props("nova", "file:/no/such/private.pem", "file:/no/such/public.pem")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("키 파일이 없습니다");
    }
}
