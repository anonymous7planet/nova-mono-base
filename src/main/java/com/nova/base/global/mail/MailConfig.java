package com.nova.base.global.mail;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/** spring.mail.host 가 있으면 SMTP, 없으면 로그로 대체 */
@Configuration
public class MailConfig {

    @Bean
    @ConditionalOnProperty(prefix = "spring.mail", name = "host")
    public EmailSender smtpEmailSender(JavaMailSender javaMailSender, AppMailProperties properties) {
        return new SmtpEmailSender(javaMailSender, properties);
    }

    @Bean
    @ConditionalOnMissingBean(EmailSender.class)
    public EmailSender loggingEmailSender(AppMailProperties properties) {
        return new LoggingEmailSender(properties);
    }
}
