package com.nova.base.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import java.util.Map;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * 회원 API 통합 테스트. 실제 스프링 + H2 DB 로 요청→응답 전체 흐름을 확인한다.
 * <p>
 * 회원가입 외 API 는 ADMIN 권한이 필요하므로 spring-security-test 의 jwt() 로 관리자 토큰을 흉내 낸다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberControllerTest {

    private static final String ADMIN_UUID = "00000000-0000-0000-0000-00000000a001";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static JwtRequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject(ADMIN_UUID)).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private ResultActions signUp(String email, String name) throws Exception {
        return mockMvc.perform(post("/api/v1/members")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(
                        new MemberCreateRequest(email, "password1234!", name, Gender.MALE))));
    }

    private String signUpAndGetUuid(String email, String name) throws Exception {
        String body = signUp(email, name).andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(body).path("data").path("uuid").asText();
    }

    @Test
    @DisplayName("회원가입 성공: 인증 없이 201, 내부 PK 는 응답에 없음, 비밀번호는 암호화 저장")
    void signUpSuccess() throws Exception {
        signUp("hong@nova.com", "홍길동")
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.uuid").isNotEmpty())
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        var row = jdbcTemplate.queryForMap("select gender, password from member where email = 'hong@nova.com'");
        assertThat(row.get("gender")).isEqualTo("M");
        assertThat((String) row.get("password")).startsWith("{bcrypt}");
    }

    @Test
    @DisplayName("회원가입 실패: 입력값 검증 → 400 + fieldErrors (이메일·이름·비밀번호)")
    void signUpInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-email\",\"password\":\"short\",\"name\":\"\",\"gender\":\"MALE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C001"))
                .andExpect(jsonPath("$.error.fieldErrors.length()").value(3));
    }

    @Test
    @DisplayName("회원가입 실패: 없는 공통코드 값 → 400")
    void signUpInvalidEnum() throws Exception {
        mockMvc.perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"email\":\"a@nova.com\",\"password\":\"password1234!\",\"name\":\"홍\",\"gender\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C004"));
    }

    @Test
    @DisplayName("회원가입 실패: 이메일 중복 → 409 + M002")
    void signUpDuplicate() throws Exception {
        signUp("dup@nova.com", "홍길동");

        signUp("dup@nova.com", "김길동")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("M002"));
    }

    @Test
    @DisplayName("단건 조회 성공 (ADMIN)")
    void getOne() throws Exception {
        String uuid = signUpAndGetUuid("get@nova.com", "홍길동");

        mockMvc.perform(get("/api/v1/members/{uuid}", uuid).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.uuid").value(uuid));
    }

    @Test
    @DisplayName("단건 조회 실패: 없는 회원 → 404 + M001")
    void getNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/members/{uuid}", "11111111-1111-1111-1111-111111111111")
                        .with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("M001"));
    }

    @Test
    @DisplayName("단건 조회 실패: UUID 형식이 아님 → 400 + C002")
    void getInvalidUuid() throws Exception {
        mockMvc.perform(get("/api/v1/members/{uuid}", "123").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C002"));
    }

    @Test
    @DisplayName("목록 조회: 키워드 검색 + 페이징 (page 는 1부터)")
    void search() throws Exception {
        signUp("a@nova.com", "홍길동");
        signUp("b@nova.com", "홍길순");
        signUp("c@nova.com", "김철수");

        mockMvc.perform(get("/api/v1/members")
                        .with(admin())
                        .param("keyword", "홍길")
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    @Test
    @DisplayName("목록 조회: 여러 조건 조합(동적 쿼리) + 정렬")
    void searchWithConditions() throws Exception {
        signUp("a@nova.com", "홍길동");
        signUp("b@nova.com", "홍길순");
        String inactive = signUpAndGetUuid("c@nova.com", "홍길자");
        mockMvc.perform(put("/api/v1/members/{uuid}", inactive)
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new MemberUpdateRequest("홍길자", Gender.FEMALE, MemberStatus.INACTIVE, MemberRole.USER))))
                .andExpect(status().isOk());

        // 키워드 + 상태 + 이메일 오름차순
        mockMvc.perform(get("/api/v1/members")
                        .with(admin())
                        .param("keyword", "홍길")
                        .param("status", "ACTIVE")
                        .param("sort", "email,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].email").value("a@nova.com"))
                .andExpect(jsonPath("$.data.content[1].email").value("b@nova.com"));

        // 성별 조건만
        mockMvc.perform(get("/api/v1/members").with(admin()).param("gender", "FEMALE"))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].email").value("c@nova.com"));
    }

    @Test
    @DisplayName("목록 조회 실패: 허용하지 않은 정렬 필드 → 400 C001")
    void searchInvalidSortField() throws Exception {
        mockMvc.perform(get("/api/v1/members").with(admin()).param("sort", "password,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C001"));
    }

    @Test
    @DisplayName("목록 조회 실패: size 100 초과 → 400")
    void searchInvalidSize() throws Exception {
        mockMvc.perform(get("/api/v1/members").with(admin()).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("size"));
    }

    @Test
    @DisplayName("수정 성공: 수정자(updatedBy)에 로그인한 관리자 UUID 가 기록된다")
    void update() throws Exception {
        String uuid = signUpAndGetUuid("upd@nova.com", "홍길동");
        MemberUpdateRequest request =
                new MemberUpdateRequest("김길동", Gender.FEMALE, MemberStatus.INACTIVE, MemberRole.ADMIN);

        mockMvc.perform(put("/api/v1/members/{uuid}", uuid)
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("김길동"))
                .andExpect(jsonPath("$.data.gender").value("FEMALE"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.createdBy").doesNotExist()) // 회원가입은 비로그인이라 null
                .andExpect(jsonPath("$.data.updatedBy").value(ADMIN_UUID));
    }

    @Test
    @DisplayName("삭제 성공 후 조회하면 404")
    void deleteMember() throws Exception {
        String uuid = signUpAndGetUuid("del@nova.com", "홍길동");

        mockMvc.perform(delete("/api/v1/members/{uuid}", uuid).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/members/{uuid}", uuid).with(admin())).andExpect(status().isNotFound());

        // Soft Delete: 행은 남아 있고 삭제 시각이 기록되며, 개인정보는 비식별화된다
        Map<String, Object> row =
                jdbcTemplate.queryForMap("select email, name, deleted_at from member where uuid = ?", uuid);
        assertThat(row.get("deleted_at")).isNotNull();
        assertThat(row.get("email")).isEqualTo("deleted-" + uuid + "@withdrawn.invalid");
        assertThat(row.get("name")).isEqualTo("탈퇴회원");

        // 삭제된 회원은 목록에서도 빠지고, 같은 이메일로 다시 가입할 수 있다
        mockMvc.perform(get("/api/v1/members").param("keyword", "withdrawn").with(admin()))
                .andExpect(jsonPath("$.data.content.length()").value(0));
        signUp("del@nova.com", "홍길동").andExpect(status().isCreated());
    }
}
