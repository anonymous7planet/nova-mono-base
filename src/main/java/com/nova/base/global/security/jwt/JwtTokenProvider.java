package com.nova.base.global.security.jwt;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Access Token(JWT) 발급기. RS256 개인키로 서명하고 헤더에 kid(키 ID) 를 넣는다.
 * <pre>
 * sub   : 회원 외부 ID (UUID). 내부 PK 는 토큰에 넣지 않는다
 * email : 이메일
 * roles : 권한 목록 (예: ["USER"])
 * </pre>
 */
@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    public static final String EMAIL_CLAIM = "email";

    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;
    private final Clock clock;
    private final JwtConfig.JwtKeyId keyId;

    public String createAccessToken(String subject, String email, Collection<String> roles) {
        return createAccessToken(subject, email, roles, Map.of());
    }

    /** extraClaims: 추가로 넣을 클레임 (예: 토큰 버전 "ver") */
    public String createAccessToken(
            String subject, String email, Collection<String> roles, Map<String, Object> extraClaims) {
        Instant now = clock.instant();
        JwtClaimsSet.Builder builder = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.issuer())
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenTtl()))
                .claim(EMAIL_CLAIM, email)
                .claim(JwtConfig.ROLES_CLAIM, List.copyOf(roles));
        extraClaims.forEach(builder::claim);
        JwtClaimsSet claims = builder.build();
        JwsHeader header =
                JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId.value()).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** Access Token 유효시간(초) */
    public long accessTokenTtlSeconds() {
        return properties.accessTokenTtl().toSeconds();
    }
}
