package com.nova.base.global.filter;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청마다 추적 번호(traceId)를 정해 로그·응답 헤더(X-Trace-Id)에 붙이는 필터.
 * <ol>
 *     <li><b>분산 추적(OpenTelemetry)이 켜져 있으면</b> 그 traceId 를 그대로 쓴다.
 *         다른 서비스가 보낸 W3C {@code traceparent} 헤더도 자동으로 이어받는다.
 *         MDC 의 traceId·spanId 는 Micrometer Tracing 이 넣어 준다.</li>
 *     <li>추적이 꺼져 있으면 요청 헤더 X-Trace-Id 를 이어받거나 새로 만든다 (32자리 16진수, W3C 와 같은 형식)</li>
 *     <li>요청 1건당 접근 로그(메서드, URI, 상태, 소요시간) 1줄 기록</li>
 * </ol>
 * 스프링의 관측 필터(ServerHttpObservationFilter, 추적 시작) 바로 다음, Security 필터보다 먼저 실행된다.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID = "traceId";
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 외부에서 받은 값은 안전한 문자만 허용 (로그 위조 방지) */
    private static final Pattern VALID_TRACE_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    private static final Pattern INVALID_OTEL_TRACE_ID = Pattern.compile("^0*$");

    private final ObjectProvider<Tracer> tracerProvider;

    public TraceIdFilter(ObjectProvider<Tracer> tracerProvider) {
        this.tracerProvider = tracerProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String tracingId = currentTracingTraceId();
        String traceId = tracingId != null ? tracingId : resolveTraceId(request.getHeader(TRACE_ID_HEADER));
        // 추적이 꺼져 있을 때만 직접 MDC 에 넣고 지운다 (켜져 있으면 Micrometer Tracing 이 관리)
        boolean ownMdc = tracingId == null || MDC.get(TRACE_ID) == null;
        if (ownMdc) {
            MDC.put(TRACE_ID, traceId);
        }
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
            if (ownMdc) {
                MDC.remove(TRACE_ID);
            }
        }
    }

    /** 분산 추적이 진행 중이면 그 traceId, 아니면 null */
    private String currentTracingTraceId() {
        Tracer tracer = tracerProvider.getIfAvailable();
        Span span = tracer == null ? null : tracer.currentSpan();
        if (span == null) {
            return null;
        }
        String traceId = span.context().traceId();
        return StringUtils.hasText(traceId)
                        && !INVALID_OTEL_TRACE_ID.matcher(traceId).matches()
                ? traceId
                : null;
    }

    static String resolveTraceId(String headerValue) {
        if (StringUtils.hasText(headerValue)
                && VALID_TRACE_ID.matcher(headerValue).matches()) {
            return headerValue;
        }
        return UUID.randomUUID().toString().replace("-", "");
    }
}
