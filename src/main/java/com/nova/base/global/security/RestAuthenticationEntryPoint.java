package com.nova.base.global.security;

import com.nova.base.global.exception.CommonErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 인증 실패 → 401 공통 응답.
 * <ul>
 *     <li>토큰 없음: C005 (인증이 필요합니다)</li>
 *     <li>토큰이 위조·만료됨: C011 (유효하지 않거나 만료된 토큰)</li>
 * </ul>
 * 표준(RFC 6750)에 맞춰 WWW-Authenticate 헤더도 내려준다.
 */
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final SecurityErrorResponder responder;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        if (authException instanceof InvalidBearerTokenException) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
            responder.write(response, CommonErrorCode.INVALID_TOKEN);
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        responder.write(response, CommonErrorCode.UNAUTHORIZED);
    }
}
