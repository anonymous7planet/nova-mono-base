package com.nova.base.domain.auth.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.nova.base.domain.auth.event.PasswordResetRequestedEvent;
import com.nova.base.domain.auth.service.PasswordResetProperties;
import com.nova.base.global.mail.EmailMessage;
import com.nova.base.global.mail.EmailSender;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PasswordResetMailListenerTest {

    private final EmailSender emailSender = mock(EmailSender.class);
    private final PasswordResetMailListener listener = new PasswordResetMailListener(
            emailSender, new PasswordResetProperties(Duration.ofMinutes(30), "https://front.nova/reset"));

    @Test
    @DisplayName("재설정 링크(주소?token=원문)와 만료 시각을 담아 보낸다")
    void sendsMail() {
        listener.onPasswordResetRequested(
                new PasswordResetRequestedEvent("hong@nova.com", "abc-_123", LocalDateTime.of(2026, 12, 12, 9, 30)));

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(captor.capture());
        EmailMessage mail = captor.getValue();
        assertThat(mail.to()).isEqualTo("hong@nova.com");
        assertThat(mail.subject()).contains("비밀번호 재설정");
        assertThat(mail.text())
                .contains("https://front.nova/reset?token=abc-_123")
                .contains("2026-12-12 09:30");
        assertThat(mail.toString()).doesNotContain("abc-_123");
    }

    @Test
    @DisplayName("메일 발송이 실패해도 예외를 밖으로 던지지 않는다 (로그만 남김)")
    void sendFailure() {
        willThrow(new IllegalStateException("smtp down")).given(emailSender).send(any());

        assertThatCode(() -> listener.onPasswordResetRequested(
                        new PasswordResetRequestedEvent("hong@nova.com", "t", LocalDateTime.now())))
                .doesNotThrowAnyException();
    }
}
