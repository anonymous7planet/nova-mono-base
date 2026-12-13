package com.nova.base.global.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TraceIdFilterTest {

    private static final String OTEL_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    private final TraceIdFilter filter = new TraceIdFilter(tracerProvider(null));

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("추적이 꺼져 있고 헤더도 없으면 32자리 traceId 를 새로 만들어 응답 헤더와 MDC 에 넣는다")
    void generate() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInChain = new AtomicReference<>();

        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/members"), response, captureMdc(mdcInChain));

        String header = response.getHeader(TraceIdFilter.TRACE_ID_HEADER);
        assertThat(header).hasSize(32).matches("[0-9a-f]+");
        assertThat(mdcInChain.get()).isEqualTo(header);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).as("요청이 끝나면 MDC 정리").isNull();
    }

    @Test
    @DisplayName("추적이 꺼져 있으면 올바른 X-Trace-Id 헤더를 그대로 이어받는다")
    void propagateHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
        request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(TraceIdFilter.TRACE_ID_HEADER)).isEqualTo("abc-123");
    }

    @Test
    @DisplayName("분산 추적이 진행 중이면 그 traceId 를 쓰고, X-Trace-Id 헤더는 무시한다")
    void useTracingTraceId() throws Exception {
        TraceIdFilter tracingFilter = new TraceIdFilter(tracerProvider(tracerWithTraceId(OTEL_TRACE_ID)));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
        request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInChain = new AtomicReference<>();

        tracingFilter.doFilter(request, response, captureMdc(mdcInChain));

        assertThat(response.getHeader(TraceIdFilter.TRACE_ID_HEADER)).isEqualTo(OTEL_TRACE_ID);
        assertThat(mdcInChain.get()).isEqualTo(OTEL_TRACE_ID);
    }

    @Test
    @DisplayName("MDC 를 Micrometer Tracing 이 이미 채웠으면 건드리지 않는다 (요청이 끝나도 지우지 않음)")
    void keepTracingMdc() throws Exception {
        MDC.put(TraceIdFilter.TRACE_ID, OTEL_TRACE_ID);
        TraceIdFilter tracingFilter = new TraceIdFilter(tracerProvider(tracerWithTraceId(OTEL_TRACE_ID)));

        tracingFilter.doFilter(
                new MockHttpServletRequest("GET", "/"), new MockHttpServletResponse(), new MockFilterChain());

        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).isEqualTo(OTEL_TRACE_ID);
    }

    @Test
    @DisplayName("추적기의 traceId 가 0 으로만 채워진(무효) 값이면 직접 만든다")
    void invalidTracingTraceId() throws Exception {
        TraceIdFilter tracingFilter = new TraceIdFilter(tracerProvider(tracerWithTraceId("0".repeat(32))));
        MockHttpServletResponse response = new MockHttpServletResponse();

        tracingFilter.doFilter(new MockHttpServletRequest("GET", "/"), response, new MockFilterChain());

        assertThat(response.getHeader(TraceIdFilter.TRACE_ID_HEADER))
                .hasSize(32)
                .isNotEqualTo("0".repeat(32));
    }

    @Test
    @DisplayName("이상한 문자가 섞인 헤더는 무시하고 새로 만든다 (로그 위조 방지)")
    void rejectInvalid() {
        assertThat(TraceIdFilter.resolveTraceId("abc\nFAKE LOG"))
                .isNotEqualTo("abc\nFAKE LOG")
                .hasSize(32);
    }

    private static MockFilterChain captureMdc(AtomicReference<String> holder) {
        return new MockFilterChain() {
            @Override
            public void doFilter(ServletRequest req, ServletResponse res) {
                holder.set(MDC.get(TraceIdFilter.TRACE_ID));
            }
        };
    }

    private static Tracer tracerWithTraceId(String traceId) {
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext context = mock(TraceContext.class);
        given(tracer.currentSpan()).willReturn(span);
        given(span.context()).willReturn(context);
        given(context.traceId()).willReturn(traceId);
        return tracer;
    }

    private static ObjectProvider<Tracer> tracerProvider(Tracer tracer) {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        if (tracer != null) {
            beanFactory.registerSingleton("tracer", tracer);
        }
        return beanFactory.getBeanProvider(Tracer.class);
    }
}
