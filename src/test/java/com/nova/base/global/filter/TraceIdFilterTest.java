package com.nova.base.global.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TraceIdFilterTest {

    private final TraceIdFilter filter = new TraceIdFilter();

    @Test
    @DisplayName("헤더가 없으면 traceId 를 새로 만들어 응답 헤더와 MDC 에 넣는다")
    void generate() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/members");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInChain = new AtomicReference<>();

        filter.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                mdcInChain.set(MDC.get(TraceIdFilter.TRACE_ID));
            }
        });

        String header = response.getHeader(TraceIdFilter.TRACE_ID_HEADER);
        assertThat(header).hasSize(16);
        assertThat(mdcInChain.get()).isEqualTo(header);
        assertThat(MDC.get(TraceIdFilter.TRACE_ID)).as("요청이 끝나면 MDC 정리").isNull();
    }

    @Test
    @DisplayName("올바른 X-Trace-Id 헤더는 그대로 이어받는다")
    void propagate() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
        request.addHeader(TraceIdFilter.TRACE_ID_HEADER, "abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(TraceIdFilter.TRACE_ID_HEADER)).isEqualTo("abc-123");
    }

    @Test
    @DisplayName("이상한 문자가 섞인 헤더는 무시하고 새로 만든다 (로그 위조 방지)")
    void rejectInvalid() {
        assertThat(TraceIdFilter.resolveTraceId("abc\nFAKE LOG"))
                .isNotEqualTo("abc\nFAKE LOG")
                .hasSize(16);
    }
}
