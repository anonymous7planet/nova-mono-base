package com.nova.base.global.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 예약 작업(@Scheduled) 켜기.
 * <p>
 * app.scheduling.enabled=false 로 끌 수 있다 (테스트, 예약 작업을 다른 서버에서만 돌릴 때).
 * 서버를 여러 대 띄우면 모든 서버에서 실행되므로, 여러 번 실행해도 안전한 작업만 둔다.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {}
