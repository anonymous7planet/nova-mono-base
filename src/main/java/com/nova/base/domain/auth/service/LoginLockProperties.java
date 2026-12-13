package com.nova.base.domain.auth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 로그인 실패 잠금 정책 (app.auth.login-lock).
 *
 * @param maxAttempts  연속 실패 허용 횟수. 이 횟수에 도달하면 잠금
 * @param lockDuration 잠금 시간
 */
@ConfigurationProperties(prefix = "app.auth.login-lock")
public record LoginLockProperties(Integer maxAttempts, Duration lockDuration) {

    public LoginLockProperties {
        if (maxAttempts == null) {
            maxAttempts = 5;
        }
        if (lockDuration == null) {
            lockDuration = Duration.ofMinutes(15);
        }
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("app.auth.login-lock.max-attempts 는 1 이상이어야 합니다.");
        }
    }
}
