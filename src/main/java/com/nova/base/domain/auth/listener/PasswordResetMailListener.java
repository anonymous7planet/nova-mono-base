package com.nova.base.domain.auth.listener;

import com.nova.base.domain.auth.event.PasswordResetRequestedEvent;
import com.nova.base.domain.auth.service.PasswordResetProperties;
import com.nova.base.global.mail.EmailMessage;
import com.nova.base.global.mail.EmailSender;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 재설정 토큰이 DB 에 저장(커밋)된 뒤에 메일을 보낸다.
 * <ul>
 *     <li>커밋 후 발송: 저장이 실패했는데 메일만 나가는 일을 막음</li>
 *     <li>비동기(@Async): 메일 서버가 느려도 API 응답이 늦어지지 않고,
 *         응답 시간 차이로 가입 여부를 알아내는 것도 어렵게 함</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetMailListener {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EmailSender emailSender;
    private final PasswordResetProperties properties;

    @Async
    @TransactionalEventListener
    public void onPasswordResetRequested(PasswordResetRequestedEvent event) {
        String link = properties.url() + "?token=" + URLEncoder.encode(event.rawToken(), StandardCharsets.UTF_8);
        String text = """
                비밀번호 재설정을 요청하셨습니다.
                아래 링크에서 새 비밀번호를 설정해 주세요. (%s 까지 유효, 한 번만 사용 가능)

                %s

                본인이 요청하지 않았다면 이 메일을 무시하세요. 비밀번호는 바뀌지 않습니다.
                """.formatted(event.expiresAt().format(TIME_FORMAT), link);
        try {
            emailSender.send(new EmailMessage(event.email(), "[Nova] 비밀번호 재설정 안내", text));
        } catch (RuntimeException e) {
            log.error("[Mail] 비밀번호 재설정 메일 발송 실패: to={}", event.email(), e);
        }
    }
}
