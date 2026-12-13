package com.nova.base.global.tracing;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 분산 추적(OpenTelemetry) 통합 테스트.
 * 다른 서비스가 보낸 W3C traceparent 헤더의 traceId 를 이어받아 응답 헤더·에러 응답에 그대로 쓰는지 확인한다.
 * (테스트는 기본으로 추적이 꺼져 있어 @AutoConfigureTracing 으로 켠다)
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTracing
class TracingIntegrationTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String TRACEPARENT = "00-" + TRACE_ID + "-00f067aa0ba902b7-01";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("traceparent 헤더의 traceId 를 이어받아 X-Trace-Id 응답 헤더로 내려준다")
    void continuesTrace() throws Exception {
        mockMvc.perform(get("/api/v1/common-codes").header("traceparent", TRACEPARENT))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", TRACE_ID));
    }

    @Test
    @DisplayName("에러 응답 본문의 traceId 도 같은 값이다 (로그 검색용)")
    void errorResponseHasTraceId() throws Exception {
        mockMvc.perform(get("/api/v1/members").header("traceparent", TRACEPARENT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.traceId").value(TRACE_ID));
    }

    @Test
    @DisplayName("traceparent 가 없으면 새 32자리 traceId 를 만든다")
    void newTrace() throws Exception {
        mockMvc.perform(get("/api/v1/common-codes"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", org.hamcrest.Matchers.matchesPattern("[0-9a-f]{32}")));
    }
}
