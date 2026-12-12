package com.nova.base.domain.member.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 회원 API 통합 테스트. 실제 스프링 + H2 DB 로 요청→응답 전체 흐름을 확인한다.
 * 각 테스트는 @Transactional 로 끝나면 롤백되어 서로 영향을 주지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private ResultActions createMember(String email, String name) throws Exception {
        return mockMvc.perform(post("/api/v1/members")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new MemberCreateRequest(email, name, Gender.MALE))));
    }

    private long createAndGetId(String email, String name) throws Exception {
        String body = createMember(email, name).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("id").asLong();
    }

    @Test
    @DisplayName("등록 성공: 201 + 공통 응답 + traceId 헤더, DB 에는 code(M) 로 저장")
    void create() throws Exception {
        createMember("hong@nova.com", "홍길동")
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("hong@nova.com"))
                .andExpect(jsonPath("$.data.gender").value("MALE"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.createdAt").exists());

        String savedGender = jdbcTemplate.queryForObject(
                "select gender from member where email = 'hong@nova.com'", String.class);
        assertThat(savedGender).isEqualTo("M");
    }

    @Test
    @DisplayName("등록 실패: 입력값 검증 → 400 + fieldErrors")
    void createInvalid() throws Exception {
        createMember("not-email", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("C001"))
                .andExpect(jsonPath("$.error.fieldErrors.length()").value(2));
    }

    @Test
    @DisplayName("등록 실패: 없는 공통코드 값 → 400")
    void createInvalidEnum() throws Exception {
        mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@nova.com\",\"name\":\"홍\",\"gender\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C004"));
    }

    @Test
    @DisplayName("등록 실패: 이메일 중복 → 409 + M002")
    void createDuplicate() throws Exception {
        createMember("dup@nova.com", "홍길동");

        createMember("dup@nova.com", "김길동")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("M002"));
    }

    @Test
    @DisplayName("단건 조회 성공")
    void getOne() throws Exception {
        long id = createAndGetId("get@nova.com", "홍길동");

        mockMvc.perform(get("/api/v1/members/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id));
    }

    @Test
    @DisplayName("단건 조회 실패: 없는 회원 → 404 + M001")
    void getNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/members/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("M001"));
    }

    @Test
    @DisplayName("단건 조회 실패: id 가 0 이하 → 400")
    void getInvalidId() throws Exception {
        mockMvc.perform(get("/api/v1/members/{id}", 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C001"));
    }

    @Test
    @DisplayName("목록 조회: 키워드 검색 + 페이징 (page 는 1부터)")
    void search() throws Exception {
        createMember("a@nova.com", "홍길동");
        createMember("b@nova.com", "홍길순");
        createMember("c@nova.com", "김철수");

        mockMvc.perform(get("/api/v1/members")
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
    @DisplayName("목록 조회 실패: size 100 초과 → 400")
    void searchInvalidSize() throws Exception {
        mockMvc.perform(get("/api/v1/members").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("size"));
    }

    @Test
    @DisplayName("수정 성공")
    void update() throws Exception {
        long id = createAndGetId("upd@nova.com", "홍길동");
        MemberUpdateRequest request = new MemberUpdateRequest("김길동", Gender.FEMALE, MemberStatus.INACTIVE);

        mockMvc.perform(put("/api/v1/members/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("김길동"))
                .andExpect(jsonPath("$.data.gender").value("FEMALE"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    @DisplayName("삭제 성공 후 조회하면 404")
    void deleteMember() throws Exception {
        long id = createAndGetId("del@nova.com", "홍길동");

        mockMvc.perform(delete("/api/v1/members/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/members/{id}", id))
                .andExpect(status().isNotFound());
    }
}
