package com.nova.base.domain.auth.service;

import com.nova.base.domain.auth.dto.LoginRequest;
import com.nova.base.domain.auth.dto.PasswordChangeRequest;
import com.nova.base.domain.auth.dto.TokenResponse;
import com.nova.base.domain.auth.dto.WithdrawRequest;
import com.nova.base.domain.auth.entity.RefreshToken;
import com.nova.base.domain.auth.exception.AuthErrorCode;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.exception.MemberErrorCode;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.service.MemberService;
import com.nova.base.global.exception.BusinessException;
import com.nova.base.global.exception.ForbiddenException;
import com.nova.base.global.exception.InvalidValueException;
import com.nova.base.global.exception.NotFoundException;
import com.nova.base.global.exception.UnauthorizedException;
import com.nova.base.global.security.jwt.JwtConfig;
import com.nova.base.global.security.jwt.JwtProperties;
import com.nova.base.global.security.jwt.JwtTokenProvider;
import com.nova.base.global.util.HashUtils;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인 · 토큰 재발급 · 로그아웃.
 * <ol>
 *     <li>로그인: 이메일/비밀번호 확인 → Access Token(JWT) + Refresh Token 발급.
 *         연속 실패가 정해진 횟수에 도달하면 일정 시간 잠금 (무차별 대입 공격 방지)</li>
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
    private final MemberService memberService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final LoginLockProperties loginLockProperties;
    private final Clock clock;

    /**
     * 실패 횟수 기록은 예외(A001)가 나도 저장되어야 하므로 UnauthorizedException 은 롤백하지 않는다.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenResponse login(LoginRequest request) {
        // 없는 이메일도 같은 에러(A001)로 응답해 가입 여부를 숨긴다
        Member member = memberRepository
                .findByEmail(request.email())
                .orElseThrow(() -> new UnauthorizedException(AuthErrorCode.INVALID_CREDENTIALS));

        LocalDateTime now = now();
        if (member.isLoginLocked(now)) {
            throw new BusinessException(AuthErrorCode.LOGIN_LOCKED);
        }
        if (!passwordEncoder.matches(request.password(), member.getPassword())) {
            boolean locked = member.recordLoginFailure(
                    loginLockProperties.maxAttempts(), now.plus(loginLockProperties.lockDuration()));
            if (locked) {
                log.warn("로그인 실패 횟수 초과로 잠금: member={}", member.getUuid());
            }
            throw new UnauthorizedException(AuthErrorCode.INVALID_CREDENTIALS);
        }
        checkActive(member);

        member.resetLoginFailure();
        refreshTokenRepository.deleteExpiredByMemberId(member.getId(), now);
        return issueTokens(member);
    }

    public TokenResponse refresh(String rawRefreshToken) {
        RefreshToken saved = refreshTokenRepository
                .findByTokenHash(HashUtils.sha256Hex(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        // 한 번 쓴 토큰은 무조건 삭제 (재사용 방지)
        refreshTokenRepository.delete(saved);
        if (saved.isExpired(now())) {
            throw new UnauthorizedException(AuthErrorCode.EXPIRED_REFRESH_TOKEN);
        }

        Member member = memberRepository
                .findById(saved.getMemberId())
                .orElseThrow(() -> new UnauthorizedException(AuthErrorCode.INVALID_REFRESH_TOKEN));
        checkActive(member);
        return issueTokens(member);
    }

    /** 본인의 Refresh Token 만 삭제한다. 이미 없으면 그냥 성공 처리 (여러 번 호출해도 안전) */
    public void logout(UUID memberUuid, String rawRefreshToken) {
        refreshTokenRepository
                .findByTokenHash(HashUtils.sha256Hex(rawRefreshToken))
                .filter(token -> memberRepository
                        .findById(token.getMemberId())
                        .map(m -> m.getUuid().equals(memberUuid))
                        .orElse(false))
                .ifPresent(refreshTokenRepository::delete);
    }

    /**
     * 비밀번호 변경. 성공하면 모든 Refresh Token 을 폐기해 다른 기기도 다시 로그인하게 한다.
     * 토큰 버전도 올라가므로 이미 발급된 Access Token 도 바로 쓸 수 없다.
     */
    public void changePassword(UUID memberUuid, PasswordChangeRequest request) {
        Member member = findMember(memberUuid);
        verifyPassword(member, request.currentPassword());
        if (passwordEncoder.matches(request.newPassword(), member.getPassword())) {
            throw new InvalidValueException(AuthErrorCode.SAME_PASSWORD);
        }
        member.changePassword(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.deleteAllByMemberId(member.getId());
    }

    /**
     * 회원 탈퇴. 비밀번호로 본인 확인 후 회원 삭제(Soft Delete)를 맡긴다.
     * Refresh Token 은 MemberDeletedEvent 리스너가 지운다.
     */
    public void withdraw(UUID memberUuid, WithdrawRequest request) {
        Member member = findMember(memberUuid);
        verifyPassword(member, request.password());
        memberService.delete(memberUuid);
        log.info("회원 탈퇴: member={}", memberUuid);
    }

    private Member findMember(UUID memberUuid) {
        return memberRepository
                .findByUuid(memberUuid)
                .orElseThrow(() -> new NotFoundException(MemberErrorCode.MEMBER_NOT_FOUND));
    }

    private void verifyPassword(Member member, String rawPassword) {
        if (!passwordEncoder.matches(rawPassword, member.getPassword())) {
            throw new InvalidValueException(AuthErrorCode.PASSWORD_MISMATCH);
        }
    }

    private TokenResponse issueTokens(Member member) {
        String accessToken = jwtTokenProvider.createAccessToken(
                member.getUuid().toString(),
                member.getEmail(),
                List.of(member.getRole().getCode()),
                Map.of(JwtConfig.TOKEN_VERSION_CLAIM, member.getTokenVersion()));

        String rawRefreshToken = HashUtils.randomUrlSafe(REFRESH_TOKEN_BYTES);
        refreshTokenRepository.save(new RefreshToken(
                member.getId(), HashUtils.sha256Hex(rawRefreshToken), now().plus(jwtProperties.refreshTokenTtl())));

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
