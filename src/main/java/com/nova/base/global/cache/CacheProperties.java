package com.nova.base.global.cache;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 캐시 설정 (app.cache).
 *
 * @param specs        캐시 이름 → Caffeine spec (예: "maximumSize=1000,expireAfterWrite=10m,recordStats")
 * @param defaultSpec  specs 에 없는 이름으로 @Cacheable 을 쓰면 적용할 설정
 */
@ConfigurationProperties(prefix = "app.cache")
public record CacheProperties(Map<String, String> specs, String defaultSpec) {

    public CacheProperties {
        specs = specs == null ? Map.of() : Map.copyOf(specs);
        defaultSpec = defaultSpec == null || defaultSpec.isBlank()
                ? "maximumSize=1000,expireAfterWrite=5m,recordStats"
                : defaultSpec;
    }
}
