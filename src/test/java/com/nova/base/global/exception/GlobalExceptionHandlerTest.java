package com.nova.base.global.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 예외 → 공통 응답 변환 검증. 스프링 전체를 띄우지 않고 테스트용 컨트롤러로 빠르게 확인한다.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("업로드 크기 초과 → 413 + C012")
    void payloadTooLarge() throws Exception {
        mockMvc.perform(get("/test/too-large"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error.code").value("C012"));
    }

    @Test
    @DisplayName("NotFoundException → 404 + C007")
    void notFound() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("C007"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    @DisplayName("상세 메시지를 준 BusinessException → 그 메시지로 응답")
    void businessWithDetailMessage() throws Exception {
        mockMvc.perform(get("/test/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("C009"))
                .andExpect(jsonPath("$.error.message").value("이미 있는 값: abc"));
    }

    @Test
    @DisplayName("@Valid 실패 → 400 + fieldErrors")
    void validation() throws Exception {
        mockMvc.perform(post("/test/valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C001"))
                .andExpect(jsonPath("$.error.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.error.fieldErrors[0].reason").value("이름은 필수입니다."));
    }

    @Test
    @DisplayName("JSON 문법 오류 → 400 + C004")
    void unreadableBody() throws Exception {
        mockMvc.perform(post("/test/valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{잘못된 json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C004"));
    }

    @Test
    @DisplayName("필수 파라미터 누락 → 400 + C003")
    void missingParameter() throws Exception {
        mockMvc.perform(get("/test/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C003"));
    }

    @Test
    @DisplayName("파라미터 타입 불일치 → 400 + C002")
    void typeMismatch() throws Exception {
        mockMvc.perform(get("/test/param").param("number", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("C002"));
    }

    @Test
    @DisplayName("지원하지 않는 HTTP 메서드 → 405 + C008")
    void methodNotAllowed() throws Exception {
        mockMvc.perform(post("/test/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("C008"));
    }

    @Test
    @DisplayName("예상 못한 예외 → 500 + C999 (내부 메시지는 노출하지 않음)")
    void unexpected() throws Exception {
        mockMvc.perform(get("/test/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("C999"))
                .andExpect(jsonPath("$.error.message").value("서버 내부 오류가 발생했습니다."));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/too-large")
        void tooLarge() {
            throw new MaxUploadSizeExceededException(10 * 1024 * 1024);
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new NotFoundException();
        }

        @GetMapping("/test/duplicate")
        void duplicate() {
            throw new DuplicateException(CommonErrorCode.DUPLICATE_RESOURCE, "이미 있는 값: abc");
        }

        @PostMapping("/test/valid")
        void valid(@RequestBody @Valid TestRequest request) {}

        @GetMapping("/test/param")
        void param(@RequestParam Integer number) {}

        @GetMapping("/test/error")
        void error() {
            throw new IllegalStateException("DB 비밀 정보가 담긴 내부 메시지");
        }
    }

    record TestRequest(@NotBlank(message = "이름은 필수입니다.") String name) {}
}
