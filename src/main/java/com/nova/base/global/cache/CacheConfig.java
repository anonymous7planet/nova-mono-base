package com.nova.base.global.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.cache.autoconfigure.CacheManagerCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 스프링 캐시(@Cacheable) + Caffeine 메모리 캐시.
 * <ul>
 *     <li>캐시마다 크기·만료 시간을 따로 정한다 (app.cache.specs)</li>
 *     <li>정하지 않은 이름은 app.cache.default-spec 적용</li>
 *     <li>서버 메모리에 있으므로 서버를 여러 대 띄우면 서버마다 따로 캐시한다.
 *         한 서버에서 지운(@CacheEvict) 내용이 다른 서버에는 만료 시간까지 남을 수 있다
 *         → 바뀌지 않거나 조금 늦게 반영돼도 되는 데이터만 캐시하거나, Redis(spring.cache.type=redis)로 교체</li>
 * </ul>
 */
@Slf4j
@EnableCaching
@Configuration
public class CacheConfig {

    @Bean
    public CacheManagerCustomizer<CaffeineCacheManager> caffeineCacheCustomizer(CacheProperties properties) {
        return cacheManager -> {
            cacheManager.setCacheSpecification(properties.defaultSpec());
            properties.specs().forEach((name, spec) -> {
                cacheManager.registerCustomCache(name, Caffeine.from(spec).build());
                log.info("캐시 등록: {} ({})", name, spec);
            });
        };
    }
}
