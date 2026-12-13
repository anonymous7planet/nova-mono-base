package com.nova.base.global.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 메일 설정 (app.mail). SMTP 접속 정보는 스프링 표준 spring.mail.* 을 쓴다.
 *
 * @param from    보내는 사람 주소
 * @param logBody SMTP 가 없을 때 본문까지 로그에 찍을지 (로컬 개발용. 운영은 false: 본문에 재설정 링크가 있음)
 */
@ConfigurationProperties(prefix = "app.mail")
public record AppMailProperties(String from, Boolean logBody) {

    public AppMailProperties {
        from = from == null || from.isBlank() ? "no-reply@nova.local" : from;
        logBody = logBody == null || logBody;
    }
}
