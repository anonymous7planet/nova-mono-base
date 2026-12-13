package com.nova.base.global.security;

import com.nova.base.global.config.CorsProperties;
import com.nova.base.global.ratelimit.RateLimitFilter;
import com.nova.base.global.ratelimit.RateLimitProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Spring Security 설정.
 * <ul>
 *     <li>세션 미사용(STATELESS) + JWT 인증 (OAuth2 Resource Server 표준 방식, RS256)</li>
 *     <li>요청 헤더 "Authorization: Bearer {accessToken}" 을 스프링 필터가 검증</li>
 *     <li>401/403 도 공통 응답 형식으로 반환</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** 인증 없이 접근 가능한 URL (모든 HTTP 메서드) */
    private static final String[] PUBLIC_URLS = {
        "/error",
        "/actuator/health",
        "/actuator/health/**",
        "/actuator/info",
        "/actuator/prometheus", // 운영은 관리 포트(8081)를 분리해 내부망에서만 접근
        "/swagger-ui.html",
        "/swagger-ui/**",
        "/v3/api-docs/**",
        "/h2-console/**",
        "/.well-known/jwks.json"
    };

    /** 인증 없이 호출하는 POST API (로그인·토큰 재발급·회원가입) */
    private static final String[] PUBLIC_POST_URLS = {
        "/api/v1/auth/login",
        "/api/v1/auth/refresh",
        "/api/v1/members",
        "/api/v1/auth/password-reset/request",
        "/api/v1/auth/password-reset/confirm"
    };

    /** 인증 없이 호출하는 GET API */
    private static final String[] PUBLIC_GET_URLS = {"/api/v1/common-codes", "/api/v1/common-codes/**"};

    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;
    private final RateLimitProperties rateLimitProperties;
    private final SecurityErrorResponder securityErrorResponder;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin())) // H2 콘솔용
                .authorizeHttpRequests(auth -> auth.requestMatchers(PUBLIC_URLS)
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_URLS)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_URLS)
                        .permitAll()
                        .requestMatchers("/api/v1/members/**")
                        .hasRole("ADMIN")
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(
                        oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                                .authenticationEntryPoint(authenticationEntryPoint)
                                .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint(authenticationEntryPoint).accessDeniedHandler(accessDeniedHandler))
                // 인증 다음에 요청 횟수 제한 (로그인 회원은 회원별로 셈)
                .addFilterAfter(
                        new RateLimitFilter(rateLimitProperties, securityErrorResponder),
                        BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(properties.allowedOrigins());
        config.setAllowedMethods(properties.allowedMethods());
        config.setAllowedHeaders(properties.allowedHeaders());
        config.setExposedHeaders(properties.exposedHeaders());
        config.setAllowCredentials(properties.allowCredentials());
        config.setMaxAge(properties.maxAge());

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /** 비밀번호 암호화 (기본 bcrypt, 저장값 앞에 {bcrypt} 접두어) */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
