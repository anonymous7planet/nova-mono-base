package com.nova.base.global.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Cache;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

class CacheConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CacheAutoConfiguration.class))
            .withUserConfiguration(CacheConfig.class)
            .withPropertyValues("spring.cache.type=caffeine");

    @Test
    @DisplayName("app.cache.specs 의 캐시를 이름별 설정(크기·통계)으로 등록한다")
    void registersSpecs() {
        runner.withBean(
                        CacheProperties.class,
                        () -> new CacheProperties(Map.of("small", "maximumSize=2,recordStats"), null))
                .run(ctx -> {
                    CacheManager cacheManager = ctx.getBean(CacheManager.class);
                    assertThat(cacheManager.getCacheNames()).contains("small");

                    Cache<Object, Object> nativeCache = nativeCache(cacheManager, "small");
                    assertThat(nativeCache.policy().eviction().orElseThrow().getMaximum())
                            .isEqualTo(2);
                    assertThat(nativeCache.policy().isRecordingStats()).isTrue();
                });
    }

    @Test
    @DisplayName("설정에 없는 이름은 기본 설정(default-spec)으로 만들어진다")
    void defaultSpec() {
        runner.withBean(CacheProperties.class, () -> new CacheProperties(null, "maximumSize=7"))
                .run(ctx -> {
                    Cache<Object, Object> nativeCache = nativeCache(ctx.getBean(CacheManager.class), "anything");
                    assertThat(nativeCache.policy().eviction().orElseThrow().getMaximum())
                            .isEqualTo(7);
                });
    }

    @Test
    @DisplayName("설정 기본값")
    void propertiesDefaults() {
        CacheProperties props = new CacheProperties(null, " ");
        assertThat(props.specs()).isEmpty();
        assertThat(props.defaultSpec()).contains("maximumSize=1000").contains("recordStats");
    }

    private static Cache<Object, Object> nativeCache(CacheManager cacheManager, String name) {
        return ((CaffeineCache) cacheManager.getCache(name)).getNativeCache();
    }
}
