package com.nova.base.global.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(OutputCaptureExtension.class)
class EmailSenderTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
            .withUserConfiguration(MailConfig.class)
            .withBean(AppMailProperties.class, () -> new AppMailProperties("no-reply@nova.com", true));

    @Test
    @DisplayName("spring.mail.host 가 없으면 로그 대체 발송기")
    void loggingWhenNoHost() {
        runner.run(ctx -> assertThat(ctx.getBean(EmailSender.class)).isInstanceOf(LoggingEmailSender.class));
    }

    @Test
    @DisplayName("spring.mail.host 가 있으면 SMTP 발송기")
    void smtpWhenHost() {
        runner.withPropertyValues("spring.mail.host=localhost")
                .run(ctx -> assertThat(ctx.getBean(EmailSender.class)).isInstanceOf(SmtpEmailSender.class));
    }

    @Test
    @DisplayName("SMTP 발송기: 보내는 사람·받는 사람·제목·본문을 채워 JavaMailSender 로 보낸다")
    void smtpSend() {
        JavaMailSender javaMailSender = mock(JavaMailSender.class);
        new SmtpEmailSender(javaMailSender, new AppMailProperties("from@nova.com", true))
                .send(new EmailMessage("to@nova.com", "제목", "본문"));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(javaMailSender).send(captor.capture());
        assertThat(captor.getValue().getFrom()).isEqualTo("from@nova.com");
        assertThat(captor.getValue().getTo()).containsExactly("to@nova.com");
        assertThat(captor.getValue().getSubject()).isEqualTo("제목");
        assertThat(captor.getValue().getText()).isEqualTo("본문");
    }

    @Test
    @DisplayName("로그 발송기: log-body=false 면 본문을 로그에 남기지 않는다")
    void loggingHidesBody(CapturedOutput output) {
        new LoggingEmailSender(new AppMailProperties(null, false))
                .send(new EmailMessage("to@nova.com", "제목", "secret-link-123"));
        assertThat(output).contains("to@nova.com").doesNotContain("secret-link-123");

        new LoggingEmailSender(new AppMailProperties(null, true))
                .send(new EmailMessage("to@nova.com", "제목", "visible-body-456"));
        assertThat(output).contains("visible-body-456");
    }

    @Test
    @DisplayName("설정 기본값과 toString 마스킹")
    void defaults() {
        AppMailProperties props = new AppMailProperties(" ", null);
        assertThat(props.from()).isEqualTo("no-reply@nova.local");
        assertThat(props.logBody()).isTrue();
        assertThat(new EmailMessage("a@b.c", "s", "body-secret").toString()).doesNotContain("body-secret");
    }
}
