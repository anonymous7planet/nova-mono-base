package com.nova.base.global.security.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.io.IOException;
import java.io.InputStream;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.util.StringUtils;

/**
 * JWT 발급(Encoder)·검증(Decoder) 설정. Spring Security 표준(OAuth2 Resource Server) 방식.
 * <p>
 * 서명: RS256 (비대칭키)
 * <ul>
 *     <li>개인키(도장): 이 서비스만 보관, 토큰 서명에 사용</li>
 *     <li>공개키(대조표): 누구에게 줘도 안전, 토큰 검증에만 사용. /.well-known/jwks.json 으로 공개</li>
 * </ul>
 * 토큰 검증 필터(BearerTokenAuthenticationFilter)는 스프링이 제공하므로 직접 만들지 않는다.
 */
@Slf4j
@Configuration
public class JwtConfig {

    /** 토큰 안 권한 목록 클레임 이름 */
    public static final String ROLES_CLAIM = "roles";

    /** 토큰 버전 클레임 (회원의 tokenVersion 과 다르면 무효) */
    public static final String TOKEN_VERSION_CLAIM = "ver";

    private static final int RSA_KEY_SIZE = 2048;

    private final JwtProperties properties;
    private final RSAKey rsaKey;

    @Autowired
    public JwtConfig(JwtProperties properties, ResourceLoader resourceLoader) {
        this.properties = properties;
        this.rsaKey = loadRsaKey(properties, resourceLoader);
    }

    /** 테스트 등에서 스프링 없이 생성할 때 */
    public JwtConfig(JwtProperties properties) {
        this(properties, new DefaultResourceLoader());
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
    }

    @Bean
    public JwtDecoder jwtDecoder(List<AccessTokenValidator> extraValidators) {
        try {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(rsaKey.toRSAPublicKey())
                    .signatureAlgorithm(SignatureAlgorithm.RS256)
                    .build();
            // 기본 검증(만료시간 등) + 발급자(iss) 검증 + 추가 규칙(AccessTokenValidator 빈)
            List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
            validators.add(JwtValidators.createDefaultWithIssuer(properties.issuer()));
            validators.addAll(extraValidators);
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
            return decoder;
        } catch (JOSEException e) {
            throw new IllegalStateException("JWT 공개키를 읽을 수 없습니다.", e);
        }
    }

    /** 공개키만 담은 JWK Set. 개인키 정보는 절대 포함하지 않는다 */
    @Bean
    public JWKSet publicJwkSet() {
        return new JWKSet(rsaKey.toPublicJWK());
    }

    /** 토큰 헤더 kid (어떤 키로 서명했는지 표시). 키를 교체할 때 구분용 */
    @Bean
    public JwtKeyId jwtKeyId() {
        return new JwtKeyId(rsaKey.getKeyID());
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

    private static RSAKey loadRsaKey(JwtProperties properties, ResourceLoader loader) {
        boolean hasPrivate = StringUtils.hasText(properties.privateKeyLocation());
        boolean hasPublic = StringUtils.hasText(properties.publicKeyLocation());

        RSAPublicKey publicKey;
        RSAPrivateKey privateKey;
        if (!hasPrivate && !hasPublic) {
            log.warn("JWT 키 위치가 비어 있어 임시 RSA 키를 생성합니다. 재시작하면 기존 토큰은 무효가 됩니다. (로컬 전용)");
            KeyPair keyPair = generateKeyPair();
            publicKey = (RSAPublicKey) keyPair.getPublic();
            privateKey = (RSAPrivateKey) keyPair.getPrivate();
        } else if (hasPrivate && hasPublic) {
            privateKey = read(loader, properties.privateKeyLocation(), true);
            publicKey = read(loader, properties.publicKeyLocation(), false);
            verifyPair(publicKey, privateKey);
        } else {
            throw new IllegalStateException("app.jwt.private-key-location 과 public-key-location 은 함께 설정해야 합니다.");
        }

        try {
            RSAKey key = new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(com.nimbusds.jose.JWSAlgorithm.RS256)
                    .build();
            // kid = 공개키 지문(RFC 7638). 같은 키면 항상 같은 값
            return new RSAKey.Builder(key)
                    .keyID(key.computeThumbprint().toString())
                    .build();
        } catch (JOSEException e) {
            throw new IllegalStateException("JWT 키 ID 를 만들 수 없습니다.", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T read(ResourceLoader loader, String location, boolean isPrivate) {
        Resource resource = loader.getResource(location);
        if (!resource.exists()) {
            throw new IllegalStateException("JWT 키 파일이 없습니다: " + location);
        }
        try (InputStream in = resource.getInputStream()) {
            return (T)
                    (isPrivate
                            ? RsaKeyConverters.pkcs8().convert(in)
                            : RsaKeyConverters.x509().convert(in));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException(
                    "JWT 키 파일 형식이 올바르지 않습니다(" + (isPrivate ? "PKCS#8" : "X.509") + " PEM): " + location, e);
        }
    }

    /** 개인키와 공개키가 같은 쌍인지 확인 (서로 다른 파일을 넣는 실수 방지) */
    private static void verifyPair(RSAPublicKey publicKey, RSAPrivateKey privateKey) {
        if (!publicKey.getModulus().equals(privateKey.getModulus())
                || (privateKey instanceof RSAPrivateCrtKey crt
                        && !crt.getPublicExponent().equals(publicKey.getPublicExponent()))) {
            throw new IllegalStateException("JWT 개인키와 공개키가 한 쌍이 아닙니다.");
        }
        if (publicKey.getModulus().bitLength() < RSA_KEY_SIZE) {
            throw new IllegalStateException("JWT RSA 키는 " + RSA_KEY_SIZE + "비트 이상이어야 합니다.");
        }
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(RSA_KEY_SIZE);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 현재 서명 키 ID */
    public record JwtKeyId(String value) {}
}
