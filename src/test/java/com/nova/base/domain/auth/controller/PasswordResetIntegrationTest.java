package com.nova.base.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.global.mail.EmailMessage;
import com.nova.base.global.mail.EmailSender;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/**
 * 비밀번호 찾기 전체 흐름: 메일 요청 → (커밋 후 비동기) 메일 발송 → 링크의 토큰으로 재설정 → 새 비밀번호로 로그인.
 * 메일은 커밋 후에 나가므로 이 테스트는 @Transactional 을 쓰지 않고, 끝나면 직접 지운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetIntegrationTest {

    private static final String EMAIL = "reset-it@nova.com";
    private static final Pattern TOKEN = Pattern.compile("\\?token=([A-Za-z0-9_\\-%]+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CapturingEmailSender mailBox;

    @TestConfiguration
    static class MailBoxConfig {
        @Bean
        @Primary
        CapturingEmailSender capturingEmailSender() {
            return new CapturingEmailSender();
        }
    }

    static class CapturingEmailSender implements EmailSender {
        final List<EmailMessage> sent = new CopyOnWriteArrayList<>();

        @Override
        public void send(EmailMessage message) {
            sent.add(message);
        }
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("delete from member where email = ?", EMAIL);
        mailBox.sent.clear();
    }

    @Test
    @DisplayName("메일 요청 → 링크로 재설정 → 옛 비밀번호 실패, 새 비밀번호 로그인 성공 → 같은 링크 재사용 불가")
    void fullFlow() throws Exception {
        mockMvc.perform(json(
                        post("/api/v1/members"), new MemberCreateRequest(EMAIL, "oldPassword1!", "재설정", Gender.MALE)))
                .andExpect(status().isCreated());

        mockMvc.perform(json(post("/api/v1/auth/password-reset/request"), Map.of("email", EMAIL)))
                .andExpect(status().isOk());
        await().atMost(Duration.ofSeconds(5)).until(() -> !mailBox.sent.isEmpty());
        EmailMessage mail = mailBox.sent.getFirst();
        assertThat(mail.to()).isEqualTo(EMAIL);
        Matcher matcher = TOKEN.matcher(mail.text());
        assertThat(matcher.find()).isTrue();
        String token = java.net.URLDecoder.decode(matcher.group(1), java.nio.charset.StandardCharsets.UTF_8);

        mockMvc.perform(json(
                        post("/api/v1/auth/password-reset/confirm"),
                        Map.of("token", token, "newPassword", "newPassword2@")))
                .andExpect(status().isOk());

        login("oldPassword1!").andExpect(status().isUnauthorized());
        login("newPassword2@").andExpect(status().isOk());

        mockMvc.perform(json(
                        post("/api/v1/auth/password-reset/confirm"),
                        Map.of("token", token, "newPassword", "another3#Pass")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("A008"));
    }

    @Test
    @DisplayName("가입되지 않은 이메일도 똑같이 200 이고, 메일은 나가지 않는다")
    void unknownEmail() throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/password-reset/request"), Map.of("email", "nobody@nova.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        Thread.sleep(300);
        assertThat(mailBox.sent).isEmpty();
    }

    @Test
    @DisplayName("입력 검증: 이메일 형식 오류 400 C002")
    void invalidEmail() throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/password-reset/request"), Map.of("email", "not-an-email")))
                .andExpect(status().isBadRequest());
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(json(post("/api/v1/auth/login"), Map.of("email", EMAIL, "password", password)));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder, Object body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(jsonMapper.writeValueAsString(body));
    }
}
