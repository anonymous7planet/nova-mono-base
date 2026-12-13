package com.nova.base.global.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.base.global.security.SecurityErrorResponder;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tools.jackson.databind.json.JsonMapper;

/** 요청 횟수 제한 필터 단위 테스트 */
class RateLimitFilterTest {

    private final RateLimitFilter filter = new RateLimitFilter(
            new RateLimitProperties(true, 3, 2, Duration.ofMinutes(1)),
            new SecurityErrorResponder(JsonMapper.builder().build()));

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("일반 API: 허용 수까지 통과하고, 넘으면 429 C013 + Retry-After")
    void defaultLimit() throws Exception {
        for (int i = 2; i >= 0; i--) {
            MockHttpServletResponse ok = call("GET", "/api/v1/files/x", "10.0.0.1");
            assertThat(ok.getStatus()).isEqualTo(200);
            assertThat(ok.getHeader("X-RateLimit-Remaining")).isEqualTo(String.valueOf(i));
        }

        MockHttpServletResponse blocked = call("GET", "/api/v1/files/x", "10.0.0.1");
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isNotNull();
        assertThat(Long.parseLong(blocked.getHeader("Retry-After"))).isPositive();
        assertThat(blocked.getContentAsString()).contains("\"code\":\"C013\"");
    }

    @Test
    @DisplayName("IP 가 다르면 따로 센다")
    void separatedByIp() throws Exception {
        for (int i = 0; i < 3; i++) {
            call("GET", "/api/v1/files/x", "10.0.0.1");
        }
        assertThat(call("GET", "/api/v1/files/x", "10.0.0.1").getStatus()).isEqualTo(429);
        assertThat(call("GET", "/api/v1/files/x", "10.0.0.2").getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("로그인 회원은 IP 가 아니라 회원별로 센다")
    void separatedByMember() throws Exception {
        login("member-a");
        for (int i = 0; i < 3; i++) {
            call("GET", "/api/v1/auth/me", "10.0.0.1");
        }
        assertThat(call("GET", "/api/v1/auth/me", "10.0.0.1").getStatus()).isEqualTo(429);

        login("member-b"); // 같은 IP 라도 다른 회원이면 통과
        assertThat(call("GET", "/api/v1/auth/me", "10.0.0.1").getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("로그인 API 는 더 엄격한 한도(authLimit)를 따로 쓴다")
    void authLimit() throws Exception {
        assertThat(call("POST", "/api/v1/auth/login", "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(call("POST", "/api/v1/auth/login", "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(call("POST", "/api/v1/auth/login", "10.0.0.1").getStatus()).isEqualTo(429);

        // 일반 API 한도는 영향 없음
        assertThat(call("GET", "/api/v1/files/x", "10.0.0.1").getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("/api 가 아닌 주소(헬스 체크 등)는 제한하지 않는다")
    void notApi() throws Exception {
        for (int i = 0; i < 10; i++) {
            assertThat(call("GET", "/actuator/health", "10.0.0.1").getStatus()).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("enabled=false 면 제한하지 않는다")
    void disabled() throws Exception {
        RateLimitFilter off = new RateLimitFilter(
                new RateLimitProperties(false, 1, 1, Duration.ofMinutes(1)),
                new SecurityErrorResponder(JsonMapper.builder().build()));
        for (int i = 0; i < 5; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            off.doFilter(request("GET", "/api/v1/files/x", "10.0.0.1"), response, new MockFilterChain());
            assertThat(response.getStatus()).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("설정 기본값과 잘못된 값 검사")
    void properties() {
        RateLimitProperties defaults = new RateLimitProperties(null, null, null, null);
        assertThat(defaults.enabled()).isTrue();
        assertThat(defaults.defaultLimit()).isEqualTo(100);
        assertThat(defaults.authLimit()).isEqualTo(10);
        assertThat(defaults.period()).isEqualTo(Duration.ofMinutes(1));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> new RateLimitProperties(true, 0, 10, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private MockHttpServletResponse call(String method, String uri, String ip) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request(method, uri, ip), response, new MockFilterChain());
        return response;
    }

    private static MockHttpServletRequest request(String method, String uri, String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr(ip);
        return request;
    }

    private static void login(String subject) {
        Jwt jwt = Jwt.withTokenValue("t")
                .header("alg", "none")
                .subject(subject)
                .claims(c -> c.putAll(Map.of("email", "a@b.c")))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
