package com.nova.base.domain.auth.security;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.global.security.jwt.AccessTokenValidator;
import com.nova.base.global.security.jwt.JwtConfig;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Access Token 즉시 무효화 검사.
 * <p>
 * 토큰의 "ver" 와 회원의 tokenVersion 이 다르면 거부한다. 비밀번호 변경·탈퇴·권한/상태 변경 때 회원의
 * 버전이 올라가므로, 그 전에 발급된 토큰은 만료 전이라도 바로 쓸 수 없다.
 * 탈퇴(삭제)·비활성 회원의 토큰도 거부한다.
 * <p>
 * 요청마다 회원 1건을 PK 수준 인덱스(uuid)로 조회한다.
 */
@Component
@RequiredArgsConstructor
public class TokenVersionValidator implements AccessTokenValidator {

    private static final OAuth2Error REVOKED = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "무효화된 토큰입니다.", null);

    private final MemberRepository memberRepository;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Optional<Member> member = parseUuid(jwt.getSubject()).flatMap(memberRepository::findByUuid);
        if (member.isEmpty() || !member.get().isActive()) {
            return OAuth2TokenValidatorResult.failure(REVOKED);
        }
        // "ver" 가 없는 토큰(이 기능 이전 발급)은 버전 0 으로 본다
        Number version = jwt.getClaim(JwtConfig.TOKEN_VERSION_CLAIM);
        int tokenVersion = version == null ? 0 : version.intValue();
        return tokenVersion == member.get().getTokenVersion()
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(REVOKED);
    }

    private static Optional<UUID> parseUuid(String subject) {
        try {
            return Optional.of(UUID.fromString(subject));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }
}
