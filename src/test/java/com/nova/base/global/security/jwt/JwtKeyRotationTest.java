package com.nova.base.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.oauth2.jwt.BadJwtException;

/**
 * JWT 키 교체 시나리오.
 * <pre>
 * 1단계: 서명=옛 키, 추가=새 키   (모든 서버가 새 키를 미리 인정)
 * 2단계: 서명=새 키, 추가=옛 키   (이미 발급된 옛 토큰도 만료 전까지 인정)
 * 3단계: 서명=새 키               (옛 토큰이 모두 만료된 뒤 옛 키 제거)
 * </pre>
 */
class JwtKeyRotationTest {

    @TempDir
    Path tempDir;

    private Key oldKey;
    private Key newKey;

    record Key(String privateLocation, String publicLocation) {}

    @BeforeEach
    void setUp() throws Exception {
        oldKey = writeKeyPair("old", 2048);
        newKey = writeKeyPair("new", 2048);
    }

    @Test
    @DisplayName("2단계: 새 키로 서명하면서, 옛 키로 서명된 토큰도 검증된다")
    void acceptsOldTokens() {
        JwtConfig before = config(oldKey);
        String oldToken = token(before);

        JwtConfig after = config(newKey, oldKey.publicLocation());
        String newToken = token(after);

        assertThat(after.jwtDecoder(List.of()).decode(oldToken).getSubject()).isEqualTo("member-uuid");
        assertThat(after.jwtDecoder(List.of()).decode(newToken).getSubject()).isEqualTo("member-uuid");
        assertThat(kid(newToken)).isNotEqualTo(kid(oldToken));
    }

    @Test
    @DisplayName("1단계: 아직 옛 키로 서명하는 서버도 새 키 토큰을 검증한다 (여러 서버 순차 배포 대비)")
    void acceptsNewTokensBeforeSwitch() {
        JwtConfig phase1 = config(oldKey, newKey.publicLocation());
        JwtConfig phase2 = config(newKey, oldKey.publicLocation());

        assertThat(phase1.jwtDecoder(List.of()).decode(token(phase2)).getSubject())
                .isEqualTo("member-uuid");
        assertThat(phase2.jwtDecoder(List.of()).decode(token(phase1)).getSubject())
                .isEqualTo("member-uuid");
    }

    @Test
    @DisplayName("3단계: 옛 키를 목록에서 빼면 옛 토큰은 거부된다")
    void rejectsRemovedKey() {
        String oldToken = token(config(oldKey));

        assertThatThrownBy(() -> config(newKey).jwtDecoder(List.of()).decode(oldToken))
                .isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("JWKS 에 서명 키 + 추가 키가 모두 공개되고, 개인키 정보는 없다")
    void jwksPublishesAll() {
        JwtConfig config = config(newKey, oldKey.publicLocation());
        JWKSet jwks = config.publicJwkSet();

        assertThat(jwks.getKeys()).hasSize(2);
        assertThat(jwks.getKeys().getFirst().getKeyID())
                .as("첫 번째는 현재 서명 키")
                .isEqualTo(config.jwtKeyId().value());
        assertThat(jwks.getKeys()).noneMatch(JWK::isPrivate);
        assertThat(jwks.getKeys())
                .allSatisfy(k -> assertThat(k.getAlgorithm().getName()).isEqualTo("RS256"));
        assertThat(jwks.toString(true)).doesNotContain("\"d\"").doesNotContain("\"p\"");
    }

    @Test
    @DisplayName("추가 키가 서명 키와 같거나 중복이면 한 번만 등록한다")
    void deduplicates() {
        JwtConfig config = config(newKey, newKey.publicLocation(), oldKey.publicLocation(), oldKey.publicLocation());

        assertThat(config.publicJwkSet().getKeys()).hasSize(2);
    }

    @Test
    @DisplayName("추가 키가 2048비트 미만이거나 파일이 없으면 시작 실패")
    void invalidAdditionalKey() throws Exception {
        Key weak = writeKeyPair("weak", 1024);
        assertThatThrownBy(() -> config(newKey, weak.publicLocation()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2048");

        String missing = "file:" + tempDir.resolve("none.pem").toAbsolutePath();
        assertThatThrownBy(() -> config(newKey, missing))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("없습니다");
    }

    @Test
    @DisplayName("설정: 빈 값·공백·중복 위치는 걸러낸다")
    void propertiesFilter() {
        JwtProperties props = new JwtProperties(
                "nova", null, null, null, null, Arrays.asList("", " ", " file:a.pem ", "file:a.pem", null));
        assertThat(props.additionalPublicKeyLocations()).containsExactly("file:a.pem");
        assertThat(new JwtProperties(null, null, null, null, null, null).additionalPublicKeyLocations())
                .isEmpty();
    }

    private static JwtConfig config(Key signing, String... additional) {
        return new JwtConfig(new JwtProperties(
                "nova",
                signing.privateLocation(),
                signing.publicLocation(),
                Duration.ofMinutes(30),
                Duration.ofDays(14),
                List.of(additional)));
    }

    private static String token(JwtConfig config) {
        JwtProperties props = new JwtProperties("nova", null, null, null, null, null);
        return new JwtTokenProvider(config.jwtEncoder(), props, Clock.systemUTC(), config.jwtKeyId())
                .createAccessToken("member-uuid", "a@nova.com", List.of("USER"));
    }

    private static String kid(String token) {
        try {
            return JWSObject.parse(token).getHeader().getKeyID();
        } catch (java.text.ParseException e) {
            throw new IllegalStateException(e);
        }
    }

    private Key writeKeyPair(String name, int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        KeyPair pair = generator.generateKeyPair();
        return new Key(
                writePem(name + "-private.pem", "PRIVATE KEY", pair.getPrivate().getEncoded()),
                writePem(name + "-public.pem", "PUBLIC KEY", pair.getPublic().getEncoded()));
    }

    private String writePem(String fileName, String type, byte[] der) throws Exception {
        String pem = "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der)
                + "\n-----END " + type + "-----\n";
        Path file = tempDir.resolve(fileName);
        Files.writeString(file, pem);
        return "file:" + file.toAbsolutePath();
    }
}
