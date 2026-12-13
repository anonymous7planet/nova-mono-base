package com.nova.base.global.security;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMetrics // 테스트에서는 지표 내보내기가 기본으로 꺼져 있어 /actuator/prometheus 를 켬
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("헬스 체크는 인증 없이 접근 가능")
    void health() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Prometheus 지표: 인증 없이 수집 가능, 앱 이름 태그·HTTP 요청 지표 포함")
    void prometheus() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());

        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("application=\"nova-mono-base\"")))
                .andExpect(content().string(containsString("jvm_memory_used_bytes")))
                .andExpect(content().string(containsString("http_server_requests_seconds_bucket")));
    }

    @Test
    @DisplayName("Swagger API 문서는 인증 없이 접근 가능")
    void swagger() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("nova-mono-base API"));
    }

    @Test
    @DisplayName("허용 목록에 없는 URL → 401 공통 응답 + traceId")
    void unauthorized() throws Exception {
        mockMvc.perform(get("/admin/secret"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("C005"))
                .andExpect(jsonPath("$.error.traceId").exists());
    }

    @Test
    @DisplayName("JWKS(공개키)는 인증 없이 조회 가능, RSA 공개키만 노출")
    void jwks() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
                .andExpect(jsonPath("$.keys[0].kid").isNotEmpty())
                .andExpect(jsonPath("$.keys[0].n").isNotEmpty())
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    @DisplayName("공통코드 조회는 인증 없이 가능")
    void commonCodesPublic() throws Exception {
        mockMvc.perform(get("/api/v1/common-codes")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("토큰 없이 보호된 API → 401 C005 + WWW-Authenticate: Bearer")
    void noToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.error.code").value("C005"));
    }

    @Test
    @DisplayName("위조된 토큰 → 401 C011")
    void invalidToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer this.is.not-a-valid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                .andExpect(jsonPath("$.error.code").value("C011"));
    }

    @Test
    @DisplayName("USER 권한으로 관리자 API(회원 목록) → 403 C006")
    void forbiddenForUser() throws Exception {
        mockMvc.perform(get("/api/v1/members").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("C006"));
    }

    @Test
    @DisplayName("CORS: 허용된 Origin 의 사전 요청(preflight) 통과")
    void corsAllowed() throws Exception {
        mockMvc.perform(options("/api/v1/members")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
    }

    @Test
    @DisplayName("CORS: 허용되지 않은 Origin 은 거부")
    void corsDenied() throws Exception {
        mockMvc.perform(options("/api/v1/members")
                        .header(HttpHeaders.ORIGIN, "http://evil.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }
}
