package com.nova.base.domain.auth.service;

import com.nova.base.domain.auth.dto.PasswordResetConfirmRequest;
import com.nova.base.domain.auth.entity.PasswordResetToken;
import com.nova.base.domain.auth.event.PasswordResetRequestedEvent;
import com.nova.base.domain.auth.exception.AuthErrorCode;
import com.nova.base.domain.auth.repository.PasswordResetTokenRepository;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.global.exception.InvalidValueException;
import com.nova.base.global.util.HashUtils;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호 찾기 (이메일 링크 방식).
 * <ol>
 *     <li>요청: 이메일 입력 → 가입된 활성 회원이면 재설정 링크 메일 발송.
 *         가입 여부를 숨기려고 결과와 상관없이 항상 성공 응답</li>
 *     <li>확인: 링크의 토큰 + 새 비밀번호 → 비밀번호 변경, 토큰 삭제(1회용),
 *         로그인 잠금 해제, 모든 기기 로그아웃(Refresh Token 삭제 + Access Token 무효화)</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PasswordResetService {

    private static final int TOKEN_BYTES = 32;

    private final MemberRepository memberRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public void request(String email) {
        memberRepository
                .findByEmail(email)
                .filter(Member::isActive)
                .ifPresentOrElse(
                        member -> {
                            // 이전에 보낸 링크는 무효 (가장 최근 링크만 사용 가능)
                            passwordResetTokenRepository.deleteAllByMemberId(member.getId());

                            String rawToken = HashUtils.randomUrlSafe(TOKEN_BYTES);
                            LocalDateTime expiresAt = now().plus(properties.tokenTtl());
                            passwordResetTokenRepository.save(
                                    new PasswordResetToken(member.getId(), HashUtils.sha256Hex(rawToken), expiresAt));
                            eventPublisher.publishEvent(
                                    new PasswordResetRequestedEvent(member.getEmail(), rawToken, expiresAt));
                            log.info("비밀번호 재설정 요청: member={}", member.getUuid());
                        },
                        () -> log.info("비밀번호 재설정 요청: 가입되지 않았거나 비활성 이메일 (응답은 동일)"));
    }

    public void confirm(PasswordResetConfirmRequest request) {
        PasswordResetToken token = passwordResetTokenRepository
                .findByTokenHash(HashUtils.sha256Hex(request.token()))
                .orElseThrow(() -> new InvalidValueException(AuthErrorCode.INVALID_RESET_TOKEN));

        // 1회용: 성공·만료와 상관없이 바로 삭제
        passwordResetTokenRepository.delete(token);
        if (token.isExpired(now())) {
            throw new InvalidValueException(AuthErrorCode.EXPIRED_RESET_TOKEN);
        }

        Member member = memberRepository
                .findById(token.getMemberId())
                .filter(Member::isActive)
                .orElseThrow(() -> new InvalidValueException(AuthErrorCode.INVALID_RESET_TOKEN));

        member.changePassword(passwordEncoder.encode(request.newPassword()));
        member.resetLoginFailure();
        passwordResetTokenRepository.deleteAllByMemberId(member.getId());
        refreshTokenRepository.deleteAllByMemberId(member.getId());
        log.info("비밀번호 재설정 완료: member={}", member.getUuid());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
