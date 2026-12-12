package com.nova.base.domain.auth.controller;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.type.Gender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 인증 흐름 통합 테스트: 회원가입 → 로그인 → 내 정보 → 재발급 → 로그아웃.
 * 실제 JWT 를 발급·검증한다 (가짜 토큰 아님).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    private static final String EMAIL = "auth@nova.com";
    private static final String PASSWORD = "password1234!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void signUp() throws Exception {
        mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new MemberCreateRequest(EMAIL, PASSWORD, "홍길동", Gender.MALE))))
                .andExpect(status().isCreated());
    }

    private ResultActions postJson(String url, Object body, String accessToken) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON).content(jsonMapper.writeValueAsString(body));
        if (accessToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
        return mockMvc.perform(request);
    }

    private JsonNode login() throws Exception {
        String body = postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", PASSWORD), null)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(body).path("data");
    }

    @Test
    @DisplayName("로그인 성공: 토큰 쌍 발급")
    void loginSuccess() throws Exception {
        postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", PASSWORD), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.accessTokenExpiresIn").value(1800));
    }

    @Test
    @DisplayName("로그인 실패: 비밀번호 틀림 → 401 A001")
    void loginFail() throws Exception {
        postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", "wrong-password"), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("A001"));
    }

    @Test
    @DisplayName("Access Token 으로 내 정보 조회")
    void me() throws Exception {
        String accessToken = login().path("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.role").value("USER"));
    }

    @Test
    @DisplayName("USER 토큰으로 관리자 API 호출 → 403")
    void userCannotAccessAdminApi() throws Exception {
        String accessToken = login().path("accessToken").asText();

        mockMvc.perform(get("/api/v1/members").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("C006"));
    }

    @Test
    @DisplayName("재발급 성공 후, 이미 쓴 Refresh Token 을 다시 쓰면 401 A002 (Rotation)")
    void refreshRotation() throws Exception {
        String oldRefresh = login().path("refreshToken").asText();

        postJson("/api/v1/auth/refresh", Map.of("refreshToken", oldRefresh), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());

        postJson("/api/v1/auth/refresh", Map.of("refreshToken", oldRefresh), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("A002"));
    }

    @Test
    @DisplayName("로그아웃하면 그 Refresh Token 은 더 이상 못 쓴다")
    void logout() throws Exception {
        JsonNode tokens = login();
        String accessToken = tokens.path("accessToken").asText();
        String refreshToken = tokens.path("refreshToken").asText();

        postJson("/api/v1/auth/logout", Map.of("refreshToken", refreshToken), accessToken)
                .andExpect(status().isOk());

        postJson("/api/v1/auth/refresh", Map.of("refreshToken", refreshToken), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("A002"));
    }

    @Test
    @DisplayName("로그아웃은 Access Token 이 필요 → 없으면 401")
    void logoutRequiresAuth() throws Exception {
        postJson("/api/v1/auth/logout", Map.of("refreshToken", "x"), null)
                .andExpect(status().isUnauthorized());
    }
}
