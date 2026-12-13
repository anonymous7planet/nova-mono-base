package com.nova.base.domain.file.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 파일 업로드 → 정보 조회 → 내려받기 → 삭제 통합 테스트 (저장 폴더는 임시 폴더) */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FileControllerTest {

    private static final String OWNER = "00000000-0000-0000-0000-00000000f001";
    private static final String OTHER = "00000000-0000-0000-0000-00000000f002";

    @TempDir
    static Path storage;

    @DynamicPropertySource
    static void storagePath(DynamicPropertyRegistry registry) {
        registry.add("app.file.storage-path", storage::toString);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    private static JwtRequestPostProcessor user(String uuid) {
        return jwt().jwt(j -> j.subject(uuid)).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    private static MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile("file", name, "application/x-anything", content);
    }

    private String upload(String name, byte[] content) throws Exception {
        String body = mockMvc.perform(
                        multipart("/api/v1/files").file(file(name, content)).with(user(OWNER)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return jsonMapper.readTree(body).path("data").path("uuid").asText();
    }

    @Test
    @DisplayName("업로드 → 정보 조회 → 내려받기: 한글 파일명, Content-Type 은 확장자 기준, 내용 그대로")
    void uploadAndDownload() throws Exception {
        byte[] content = "월간 보고서".getBytes(StandardCharsets.UTF_8);
        String uuid = upload("월간 보고서.txt", content);

        mockMvc.perform(get("/api/v1/files/{uuid}/info", uuid).with(user(OTHER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.originalName").value("월간 보고서.txt"))
                .andExpect(jsonPath("$.data.contentType").value("text/plain"))
                .andExpect(jsonPath("$.data.size").value(content.length))
                .andExpect(jsonPath("$.data.createdBy").value(OWNER))
                .andExpect(jsonPath("$.data.downloadUrl").value("/api/v1/files/" + uuid))
                .andExpect(jsonPath("$.data.storedPath").doesNotExist());

        mockMvc.perform(get("/api/v1/files/{uuid}", uuid).with(user(OTHER)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("UTF-8''")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(content));
    }

    @Test
    @DisplayName("허용하지 않은 확장자 → 400 F002")
    void extensionNotAllowed() throws Exception {
        mockMvc.perform(multipart("/api/v1/files")
                        .file(file("virus.exe", new byte[] {1}))
                        .with(user(OWNER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("F002"));
    }

    @Test
    @DisplayName("확장자만 바꾼 실행 파일(virus.exe → photo.png) → 400 F007")
    void contentMismatch() throws Exception {
        byte[] exe = {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00, 0x04, 0x00, 0x00, 0x00};
        mockMvc.perform(multipart("/api/v1/files").file(file("photo.png", exe)).with(user(OWNER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("F007"));
    }

    @Test
    @DisplayName("빈 파일 → 400 F001")
    void emptyFile() throws Exception {
        mockMvc.perform(multipart("/api/v1/files")
                        .file(file("a.txt", new byte[0]))
                        .with(user(OWNER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("F001"));
    }

    @Test
    @DisplayName("file 파트 없음 → 400 C003")
    void missingPart() throws Exception {
        mockMvc.perform(multipart("/api/v1/files").with(user(OWNER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C003"));
    }

    @Test
    @DisplayName("로그인하지 않으면 업로드·내려받기 모두 401")
    void requiresAuth() throws Exception {
        mockMvc.perform(multipart("/api/v1/files").file(file("a.txt", new byte[] {1})))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/files/{uuid}", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("삭제: 남의 파일은 403 F006, 본인은 성공 → 이후 404 F004")
    void deleteFile() throws Exception {
        String uuid = upload("a.txt", "abc".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(delete("/api/v1/files/{uuid}", uuid).with(user(OTHER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("F006"));

        mockMvc.perform(delete("/api/v1/files/{uuid}", uuid).with(user(OWNER))).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/files/{uuid}", uuid).with(user(OWNER)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("F004"));
    }

    @Test
    @DisplayName("업로드 요청은 multipart 여야 함 → JSON 이면 415 C010")
    void requiresMultipart() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/files")
                        .with(user(OWNER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("C010"));
    }
}
