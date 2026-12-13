package com.nova.base.global.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청마다 추적 번호(traceId)를 붙이는 필터.
 * <ol>
 *     <li>요청 헤더 X-Trace-Id 가 있으면 그대로 사용 (다른 서비스에서 넘어온 번호 이어받기)</li>
 *     <li>없으면 새로 생성</li>
 *     <li>MDC 에 넣어 모든 로그에 찍히게 하고, 응답 헤더에도 내려준다</li>
 *     <li>요청 1건당 접근 로그(메서드, URI, 상태, 소요시간) 1줄 기록</li>
 * </ol>
 * Security 필터보다 먼저 실행되도록 가장 높은 우선순위를 준다.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID = "traceId";
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 외부에서 받은 값은 안전한 문자만 허용 (로그 위조 방지) */
    private static final Pattern VALID_TRACE_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = resolveTraceId(request.getHeader(TRACE_ID_HEADER));
        MDC.put(TRACE_ID, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);

        long start = System.currentTimeMillis();
        try {
            chain.doFilter(request, response);
        } finally {
            log.info(
                    "{} {} -> {} ({}ms)",
                    request.getMethod(),
                    request.getRequestURI(),
                    response.getStatus(),
                    System.currentTimeMillis() - start);
            MDC.remove(TRACE_ID);
        }
    }

    static String resolveTraceId(String headerValue) {
        if (StringUtils.hasText(headerValue)
                && VALID_TRACE_ID.matcher(headerValue).matches()) {
            return headerValue;
        }
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
