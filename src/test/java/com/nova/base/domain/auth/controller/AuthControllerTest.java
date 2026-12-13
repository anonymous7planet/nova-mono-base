package com.nova.base.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.type.Gender;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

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

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
                .andReturn()
                .getResponse()
                .getContentAsString();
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
    @DisplayName("5번 연속 실패하면 잠겨서 맞는 비밀번호도 423 A005 → 관리자가 풀면 다시 로그인")
    void loginLockAndAdminUnlock() throws Exception {
        for (int i = 0; i < 5; i++) {
            postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", "wrong-password"), null)
                    .andExpect(status().isUnauthorized());
        }
        postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", PASSWORD), null)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.error.code").value("A005"));

        String uuid = jdbcTemplate.queryForObject("select uuid from member where email = ?", String.class, EMAIL);
        mockMvc.perform(post("/api/v1/members/{uuid}/unlock", uuid)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lockedUntil").doesNotExist());

        login();
    }

    @Test
    @DisplayName("잠금 해제 API 는 ADMIN 만 → USER 는 403")
    void unlockRequiresAdmin() throws Exception {
        String uuid = jdbcTemplate.queryForObject("select uuid from member where email = ?", String.class, EMAIL);
        mockMvc.perform(post("/api/v1/members/{uuid}/unlock", uuid)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    private ResultActions sendJson(MockHttpServletRequestBuilder request, Object body, String accessToken)
            throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    @Test
    @DisplayName("비밀번호 변경: 예전 Refresh Token 폐기, 새 비밀번호로만 로그인")
    void changePassword() throws Exception {
        JsonNode tokens = login();
        String newPassword = "newPassword5678!";

        sendJson(
                        patch("/api/v1/auth/me/password"),
                        Map.of("currentPassword", PASSWORD, "newPassword", newPassword),
                        tokens.path("accessToken").asText())
                .andExpect(status().isOk());

        postJson(
                        "/api/v1/auth/refresh",
                        Map.of("refreshToken", tokens.path("refreshToken").asText()),
                        null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("A002"));
        postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", PASSWORD), null)
                .andExpect(status().isUnauthorized());
        postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", newPassword), null)
                .andExpect(status().isOk());

        // 만료 전이라도 예전 Access Token 은 바로 거부 (토큰 버전 불일치)
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokens.path("accessToken").asText()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("C011"));
    }

    @Test
    @DisplayName("비밀번호 변경: 현재 비밀번호 틀림 400 A006, 새 비밀번호 너무 짧음 400 C001")
    void changePasswordInvalid() throws Exception {
        String accessToken = login().path("accessToken").asText();

        sendJson(
                        patch("/api/v1/auth/me/password"),
                        Map.of("currentPassword", "wrong-password", "newPassword", "newPassword5678!"),
                        accessToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("A006"));
        sendJson(
                        patch("/api/v1/auth/me/password"),
                        Map.of("currentPassword", PASSWORD, "newPassword", "short"),
                        accessToken)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C001"));
    }

    @Test
    @DisplayName("회원 탈퇴: 이후 로그인 불가(A001), 토큰 재발급 불가(A002), 같은 이메일로 재가입 가능")
    void withdraw() throws Exception {
        JsonNode tokens = login();

        sendJson(
                        delete("/api/v1/auth/me"),
                        Map.of("password", PASSWORD),
                        tokens.path("accessToken").asText())
                .andExpect(status().isOk());

        postJson("/api/v1/auth/login", Map.of("email", EMAIL, "password", PASSWORD), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("A001"));
        postJson(
                        "/api/v1/auth/refresh",
                        Map.of("refreshToken", tokens.path("refreshToken").asText()),
                        null)
                .andExpect(jsonPath("$.error.code").value("A002"));

        // Refresh Token 은 삭제 이벤트 리스너가 모두 지웠다
        Integer tokenCount = jdbcTemplate.queryForObject(
                "select count(*) from refresh_token t join member m on t.member_id = m.id where m.deleted_at is not null",
                Integer.class);
        assertThat(tokenCount).isZero();

        // 탈퇴 전에 받은 Access Token 도 바로 거부
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokens.path("accessToken").asText()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("C011"));

        // 같은 이메일로 다시 가입 가능
        signUp();
    }

    @Test
    @DisplayName("회원 탈퇴: 로그인하지 않으면 401")
    void withdrawRequiresAuth() throws Exception {
        mockMvc.perform(delete("/api/v1/auth/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"x\"}"))
                .andExpect(status().isUnauthorized());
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
        postJson("/api/v1/auth/logout", Map.of("refreshToken", "x"), null).andExpect(status().isUnauthorized());
    }
}
