package com.nova.base.domain.member.init;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** 시작 시 만들 관리자 계정 (app.init-admin.*). 값은 환경변수로만 넣는다. */
@ConfigurationProperties(prefix = "app.init-admin")
public record InitAdminProperties(String email, String password) {

    public boolean isConfigured() {
        return StringUtils.hasText(email) && StringUtils.hasText(password);
    }
}
