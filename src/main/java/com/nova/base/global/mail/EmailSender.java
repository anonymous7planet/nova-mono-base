package com.nova.base.global.mail;

/**
 * 메일 발송 창구. 도메인 코드는 이 인터페이스만 쓴다.
 * <ul>
 *     <li>{@link SmtpEmailSender}: spring.mail.host 가 있으면 실제 SMTP 로 발송</li>
 *     <li>{@link LoggingEmailSender}: 없으면 로그로만 남김 (로컬 개발용)</li>
 * </ul>
 * SES·SendGrid 등 다른 방식은 이 인터페이스를 구현한 빈을 추가하면 된다.
 */
public interface EmailSender {

    void send(EmailMessage message);
}
