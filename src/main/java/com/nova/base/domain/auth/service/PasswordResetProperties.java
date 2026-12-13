package com.nova.base.domain.auth.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 비밀번호 재설정 설정 (app.auth.password-reset).
 *
 * @param tokenTtl 재설정 링크 유효 시간
 * @param url      메일에 넣을 프론트엔드 화면 주소 (뒤에 ?token=... 이 붙음)
 */
@ConfigurationProperties(prefix = "app.auth.password-reset")
public record PasswordResetProperties(Duration tokenTtl, String url) {

    public PasswordResetProperties {
        tokenTtl = tokenTtl == null ? Duration.ofMinutes(30) : tokenTtl;
        url = url == null || url.isBlank() ? "http://localhost:3000/password-reset" : url;
    }
}
