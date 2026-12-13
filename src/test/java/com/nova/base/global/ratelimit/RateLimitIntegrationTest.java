package com.nova.base.global.ratelimit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** 실제 Security 필터 체인에 요청 횟수 제한이 걸려 있는지 확인 */
@SpringBootTest(properties = {"app.rate-limit.enabled=true", "app.rate-limit.default-limit=2"})
@AutoConfigureMockMvc
class RateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("허용 수를 넘으면 공통 응답 형식의 429 C013")
    void tooManyRequests() throws Exception {
        String uri = "/api/v1/common-codes";
        mockMvc.perform(get(uri).with(r -> {
                    r.setRemoteAddr("192.168.0.10");
                    return r;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "1"));
        mockMvc.perform(get(uri).with(r -> {
                    r.setRemoteAddr("192.168.0.10");
                    return r;
                }))
                .andExpect(status().isOk());

        mockMvc.perform(get(uri).with(r -> {
                    r.setRemoteAddr("192.168.0.10");
                    return r;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("C013"));
    }
}
