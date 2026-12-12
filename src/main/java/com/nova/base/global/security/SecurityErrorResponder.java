package com.nova.base.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nova.base.global.common.response.ApiResponse;
import com.nova.base.global.common.response.ErrorResponse;
import com.nova.base.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Security 필터 단계의 에러(401/403)를 공통 응답 JSON 으로 써 준다.
 * (필터 단계는 ControllerAdvice 가 잡지 못하기 때문)
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorResponder {

    private final ObjectMapper objectMapper;

    public void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(ErrorResponse.of(errorCode)));
    }
}
