package com.nova.base.domain.auth.event;

import java.time.LocalDateTime;

/**
 * 비밀번호 재설정이 요청됨 → 커밋 후 메일 발송.
 *
 * @param email     받는 사람
 * @param rawToken  재설정 토큰 원문 (메일 링크에만 쓴다)
 * @param expiresAt 만료 시각
 */
public record PasswordResetRequestedEvent(String email, String rawToken, LocalDateTime expiresAt) {

    @Override
    public String toString() {
        return "PasswordResetRequestedEvent[email=" + email + ", rawToken=****, expiresAt=" + expiresAt + "]";
    }
}
