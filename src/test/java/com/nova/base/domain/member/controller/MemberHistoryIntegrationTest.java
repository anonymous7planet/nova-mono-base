package com.nova.base.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 회원 변경 이력(Envers) 통합 테스트.
 * 이력은 트랜잭션이 커밋될 때 기록되므로 @Transactional 을 쓰지 않고, 끝나면 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MemberHistoryIntegrationTest {

    private static final String ADMIN_UUID = "00000000-0000-0000-0000-00000000a0d1";
    private static final String EMAIL = "history@nova.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static JwtRequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject(ADMIN_UUID)).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @AfterEach
    void cleanUp() {
        List<Long> ids = jdbcTemplate.queryForList(
                "select id from member where email = ? or email like 'deleted-%@withdrawn.invalid'", Long.class, EMAIL);
        for (Long id : ids) {
            List<Long> revs = jdbcTemplate.queryForList("select rev from member_aud where id = ?", Long.class, id);
            jdbcTemplate.update("delete from member_aud where id = ?", id);
            revs.forEach(rev -> jdbcTemplate.update(
                    "delete from audit_revision where id = ? and not exists "
                            + "(select 1 from member_aud where rev = ?) and not exists (select 1 from upload_file_aud where rev = ?)",
                    rev,
                    rev,
                    rev));
            jdbcTemplate.update("delete from member where id = ?", id);
        }
    }

    @Test
    @DisplayName("가입 → 관리자 수정 → 로그인 실패(기록 안 됨) → 이력: 최근 순, 바꾼 사람·traceId 기록, 비밀번호 없음")
    void history() throws Exception {
        String uuid = signUp();

        String traceId = mockMvc.perform(put("/api/v1/members/{uuid}", uuid)
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new MemberUpdateRequest("이력수정", Gender.FEMALE, MemberStatus.ACTIVE, MemberRole.ADMIN))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getHeader("X-Trace-Id");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(Map.of("email", EMAIL, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());

        JsonNode data = history(uuid);
        assertThat(data).hasSize(2);

        JsonNode updated = data.get(0);
        assertThat(updated.path("type").asText()).isEqualTo("UPDATE");
        assertThat(updated.path("changedBy").asText()).isEqualTo(ADMIN_UUID);
        assertThat(updated.path("traceId").asText())
                .as("응답 헤더의 추적 번호와 같다")
                .isEqualTo(traceId)
                .isNotBlank();
        assertThat(updated.path("name").asText()).isEqualTo("이력수정");
        assertThat(updated.path("role").asText()).isEqualTo("ADMIN");
        assertThat(updated.path("tokenVersion").asInt()).as("권한이 바뀌어 토큰 버전 증가").isEqualTo(1);

        JsonNode created = data.get(1);
        assertThat(created.path("type").asText()).isEqualTo("CREATE");
        assertThat(created.path("changedBy").isNull()).as("회원가입은 로그인 없이").isTrue();
        assertThat(created.path("name").asText()).isEqualTo("이력");
        assertThat(created.path("revision").asLong())
                .isLessThan(updated.path("revision").asLong());

        assertThat(data.toString()).doesNotContain("password").doesNotContain("{bcrypt}");
    }

    @Test
    @DisplayName("탈퇴(삭제)한 회원도 이력을 볼 수 있고, 지난 이력의 이메일·이름도 익명화된다")
    void deletedMember() throws Exception {
        String uuid = signUp();

        mockMvc.perform(delete("/api/v1/members/{uuid}", uuid).with(admin())).andExpect(status().isOk());

        JsonNode data = history(uuid);
        assertThat(data.get(0).path("type").asText()).isEqualTo("DELETE");
        assertThat(data.get(data.size() - 1).path("type").asText()).isEqualTo("CREATE");
        for (JsonNode row : data) {
            assertThat(row.path("email").asText()).isEqualTo("deleted-" + uuid + "@withdrawn.invalid");
            assertThat(row.path("name").asText()).isEqualTo("탈퇴회원");
        }
    }

    @Test
    @DisplayName("이력이 없는 회원은 404 M001, ADMIN 이 아니면 403")
    void notFoundAndForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/members/{uuid}/history", UUID.randomUUID()).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("M001"));

        mockMvc.perform(get("/api/v1/members/{uuid}/history", UUID.randomUUID())
                        .with(jwt().jwt(j -> j.subject(ADMIN_UUID))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    private String signUp() throws Exception {
        String body = mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new MemberCreateRequest(EMAIL, "password1234!", "이력", Gender.MALE))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return jsonMapper.readTree(body).path("data").path("uuid").asText();
    }

    private JsonNode history(String uuid) throws Exception {
        String body = mockMvc.perform(
                        get("/api/v1/members/{uuid}/history", uuid).with(admin()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return jsonMapper.readTree(body).path("data");
    }
}
