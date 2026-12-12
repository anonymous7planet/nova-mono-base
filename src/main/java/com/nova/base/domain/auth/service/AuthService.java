package com.nova.base.domain.auth.service;

import com.nova.base.domain.auth.dto.LoginRequest;
import com.nova.base.domain.auth.dto.TokenResponse;
import com.nova.base.domain.auth.entity.RefreshToken;
import com.nova.base.domain.auth.exception.AuthErrorCode;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.global.exception.ForbiddenException;
import com.nova.base.global.exception.UnauthorizedException;
import com.nova.base.global.security.jwt.JwtProperties;
import com.nova.base.global.security.jwt.JwtTokenProvider;
import com.nova.base.global.util.HashUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 로그인 · 토큰 재발급 · 로그아웃.
 * <ol>
 *     <li>로그인: 이메일/비밀번호 확인 → Access Token(JWT) + Refresh Token 발급</li>
 *     <li>재발급: Refresh Token 확인 → 기존 것 삭제 후 새 쌍 발급 (Rotation)</li>
 *     <li>로그아웃: Refresh Token 삭제 (Access Token 은 짧게 살다가 만료)</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    public TokenResponse login(LoginRequest request) {
        Member member = memberRepository.findByEmail(request.email())
                .filter(m -> passwordEncoder.matches(request.password(), m.getPassword()))
                .orElseThrow(() -> new UnauthorizedException(AuthErrorCode.INVALID_CREDENTIALS));
        checkActive(member);

        refreshTokenRepository.deleteExpiredByMemberId(member.getId(), now());
        return issueTokens(member);
    }

    public TokenResponse refresh(String rawRefreshToken) {
        RefreshToken saved = refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        // 한 번 쓴 토큰은 무조건 삭제 (재사용 방지)
        refreshTokenRepository.delete(saved);
        if (saved.isExpired(now())) {
            throw new UnauthorizedException(AuthErrorCode.EXPIRED_REFRESH_TOKEN);
        }

        Member member = memberRepository.findById(saved.getMemberId())
                .orElseThrow(() -> new UnauthorizedException(AuthErrorCode.INVALID_REFRESH_TOKEN));
        checkActive(member);
        return issueTokens(member);
    }

    /** 본인의 Refresh Token 만 삭제한다. 이미 없으면 그냥 성공 처리 (여러 번 호출해도 안전) */
    public void logout(UUID memberUuid, String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex(rawRefreshToken))
                .filter(token -> memberRepository.findById(token.getMemberId())
                        .map(m -> m.getUuid().equals(memberUuid))
                        .orElse(false))
                .ifPresent(refreshTokenRepository::delete);
    }

    private TokenResponse issueTokens(Member member) {
        String accessToken = jwtTokenProvider.createAccessToken(
                member.getUuid().toString(), member.getEmail(), List.of(member.getRole().getCode()));

        String rawRefreshToken = HashUtils.randomUrlSafe(REFRESH_TOKEN_BYTES);
        refreshTokenRepository.save(new RefreshToken(
                member.getId(),
                HashUtils.sha256Hex(rawRefreshToken),
                now().plus(jwtProperties.refreshTokenTtl())));

        return TokenResponse.bearer(
                accessToken, jwtTokenProvider.accessTokenTtlSeconds(),
                rawRefreshToken, jwtProperties.refreshTokenTtl().toSeconds());
    }

    private void checkActive(Member member) {
        if (!member.isActive()) {
            throw new ForbiddenException(AuthErrorCode.INACTIVE_MEMBER);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

}
