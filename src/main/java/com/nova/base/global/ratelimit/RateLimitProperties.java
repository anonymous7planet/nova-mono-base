package com.nova.base.global.ratelimit;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * API 요청 횟수 제한 설정 (app.rate-limit).
 *
 * @param enabled      켜기
 * @param defaultLimit 일반 API: 기간당 허용 요청 수 (로그인 회원은 회원별, 아니면 IP 별)
 * @param authLimit    로그인·토큰 재발급·회원가입: 기간당 허용 요청 수 (IP 별, 무차별 대입 방지)
 * @param period       기간 (이 시간 동안 허용 수만큼 다시 채워짐)
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(Boolean enabled, Integer defaultLimit, Integer authLimit, Duration period) {

    public RateLimitProperties {
        enabled = enabled == null || enabled;
        defaultLimit = defaultLimit == null ? 100 : defaultLimit;
        authLimit = authLimit == null ? 10 : authLimit;
        period = period == null ? Duration.ofMinutes(1) : period;
        if (defaultLimit < 1 || authLimit < 1 || period.isZero() || period.isNegative()) {
            throw new IllegalArgumentException("app.rate-limit 값은 1 이상이어야 합니다.");
        }
    }
}
