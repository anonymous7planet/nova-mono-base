package com.nova.base.global.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.nova.base.global.exception.CommonErrorCode;
import com.nova.base.global.security.SecurityErrorResponder;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * API 요청 횟수 제한 (Bucket4j, 토큰 버킷 방식).
 * <ul>
 *     <li>일반 API(/api/**): 로그인 회원은 회원별, 아니면 IP 별로 기간당 defaultLimit 회</li>
 *     <li>로그인·재발급·회원가입·비밀번호 재설정: IP 별로 기간당 authLimit 회 (무차별 대입 방지)</li>
 *     <li>넘으면 429 C013 + Retry-After(초) 헤더. 남은 횟수는 X-RateLimit-Remaining 헤더</li>
 * </ul>
 * 카운터는 서버 메모리에 있다 → 서버를 여러 대 띄우면 서버마다 따로 센다.
 * 정확히 합쳐서 세야 하면 Bucket4j 의 Redis 연동(bucket4j-redis)으로 바꾼다.
 * <p>
 * Spring Security 필터 체인 안(인증 다음)에서 실행된다 → 로그인 회원을 알 수 있다.
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> AUTH_PATHS =
            Set.of("/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/members");

    private final RateLimitProperties properties;
    private final SecurityErrorResponder errorResponder;

    /** 키(정책:회원 또는 IP) → 버킷. 오래 안 쓴 키는 자동으로 지움 */
    private final Cache<String, Bucket> buckets;

    public RateLimitFilter(RateLimitProperties properties, SecurityErrorResponder errorResponder) {
        this.properties = properties;
        this.errorResponder = errorResponder;
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(properties.period().multipliedBy(2))
                .maximumSize(100_000)
                .build();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.enabled() || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean authRequest = isAuthRequest(request);
        String key = authRequest ? "auth:" + request.getRemoteAddr() : "api:" + clientKey(request);
        int limit = authRequest ? properties.authLimit() : properties.defaultLimit();

        Bucket bucket = buckets.get(key, k -> newBucket(limit, properties.period()));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
            chain.doFilter(request, response);
            return;
        }

        long retryAfter = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1);
        log.warn("[RateLimit] 요청 제한 초과: key={}, uri={}", key, request.getRequestURI());
        response.setHeader("Retry-After", String.valueOf(retryAfter));
        response.setHeader("X-RateLimit-Remaining", "0");
        errorResponder.write(response, CommonErrorCode.TOO_MANY_REQUESTS);
    }

    private static boolean isAuthRequest(HttpServletRequest request) {
        return HttpMethod.POST.matches(request.getMethod()) && AUTH_PATHS.contains(request.getRequestURI());
    }

    /** 로그인 회원이면 회원 UUID, 아니면 IP */
    private static String clientKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return "member:" + jwt.getSubject();
        }
        return "ip:" + request.getRemoteAddr();
    }

    private static Bucket newBucket(int limit, Duration period) {
        return Bucket.builder()
                .addLimit(l -> l.capacity(limit).refillGreedy(limit, period))
                .build();
    }
}
