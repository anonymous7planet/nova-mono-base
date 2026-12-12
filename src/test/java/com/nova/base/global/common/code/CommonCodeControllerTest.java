package com.nova.base.global.common.code;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CommonCodeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("전체 공통코드 조회: CommonCode 를 구현한 enum 이 자동 등록된다")
    void findAll() throws Exception {
        mockMvc.perform(get("/api/v1/common-codes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.Gender").isArray())
                .andExpect(jsonPath("$.data.MemberStatus").isArray());
    }

    @Test
    @DisplayName("공통코드 그룹 조회: name / code / description")
    void findByName() throws Exception {
        mockMvc.perform(get("/api/v1/common-codes/Gender"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("MALE"))
                .andExpect(jsonPath("$.data[0].code").value("M"))
                .andExpect(jsonPath("$.data[0].description").value("남성"));
    }

    @Test
    @DisplayName("없는 공통코드 그룹 → 404")
    void notFound() throws Exception {
        mockMvc.perform(get("/api/v1/common-codes/Unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("C007"));
    }
}
