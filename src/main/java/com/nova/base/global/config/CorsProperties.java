package com.nova.base.global.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * CORS 설정값 (application.yml 의 app.cors.*).
 * CORS: 브라우저가 "다른 주소의 프론트엔드"에서 API 호출을 허용할지 정하는 출입 명단.
 */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(
        List<String> allowedOrigins,
        List<String> allowedMethods,
        List<String> allowedHeaders,
        List<String> exposedHeaders,
        boolean allowCredentials,
        long maxAge) {
    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : allowedOrigins;
        allowedMethods =
                allowedMethods == null ? List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS") : allowedMethods;
        allowedHeaders = allowedHeaders == null ? List.of("*") : allowedHeaders;
        exposedHeaders = exposedHeaders == null ? List.of() : exposedHeaders;
        maxAge = maxAge <= 0 ? 3600 : maxAge;
    }
}
