package com.nova.base.global.mail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * SMTP 설정이 없을 때 쓰는 대체 발송기: 실제로 보내지 않고 로그로만 남긴다.
 * 본문은 app.mail.log-body=true 일 때만 찍는다 (운영 프로필은 false).
 */
@Slf4j
@RequiredArgsConstructor
public class LoggingEmailSender implements EmailSender {

    private final AppMailProperties properties;

    @Override
    public void send(EmailMessage message) {
        if (properties.logBody()) {
            log.info(
                    "[Mail] SMTP 미설정 → 로그로 대체. to={}, subject={}\n{}", message.to(), message.subject(), message.text());
        } else {
            log.warn("[Mail] SMTP 미설정 → 발송 안 됨. to={}, subject={}", message.to(), message.subject());
        }
    }
}
