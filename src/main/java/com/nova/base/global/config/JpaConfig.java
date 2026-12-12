package com.nova.base.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** BaseTimeEntity 의 생성/수정일시 자동 입력 활성화 */
@Configuration
@EnableJpaAuditing
public class JpaConfig {
}
