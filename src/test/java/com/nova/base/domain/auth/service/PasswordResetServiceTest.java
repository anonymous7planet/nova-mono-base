package com.nova.base.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.nova.base.domain.auth.dto.PasswordResetConfirmRequest;
import com.nova.base.domain.auth.entity.PasswordResetToken;
import com.nova.base.domain.auth.event.PasswordResetRequestedEvent;
import com.nova.base.domain.auth.exception.AuthErrorCode;
import com.nova.base.domain.auth.repository.PasswordResetTokenRepository;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.exception.BusinessException;
import com.nova.base.global.util.HashUtils;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T00:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PasswordResetService service;
    private Member member;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(
                memberRepository,
                passwordResetTokenRepository,
                refreshTokenRepository,
                passwordEncoder,
                new PasswordResetProperties(Duration.ofMinutes(30), "http://front/reset"),
                eventPublisher,
                CLOCK);
        member = Member.builder()
                .email("hong@nova.com")
                .password("{bcrypt}old")
                .name("홍길동")
                .gender(Gender.MALE)
                .role(MemberRole.USER)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
    }

    @Test
    @DisplayName("요청: 가입된 회원이면 이전 토큰을 지우고, 해시만 저장한 뒤 메일 이벤트를 보낸다")
    void requestForMember() {
        given(memberRepository.findByEmail("hong@nova.com")).willReturn(Optional.of(member));

        service.request("hong@nova.com");

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        ArgumentCaptor<PasswordResetRequestedEvent> event = ArgumentCaptor.forClass(PasswordResetRequestedEvent.class);
        then(passwordResetTokenRepository).should().deleteAllByMemberId(1L);
        then(passwordResetTokenRepository).should().save(saved.capture());
        then(eventPublisher).should().publishEvent(event.capture());

        // DB 에는 원문이 아닌 해시, 메일에는 원문
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(HashUtils.sha256Hex(event.getValue().rawToken()));
        assertThat(saved.getValue().getTokenHash())
                .isNotEqualTo(event.getValue().rawToken());
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plusMinutes(30));
        assertThat(event.getValue().email()).isEqualTo("hong@nova.com");
        assertThat(event.getValue().toString()).doesNotContain(event.getValue().rawToken());
    }

    @Test
    @DisplayName("요청: 없는 이메일·비활성 회원이면 아무것도 하지 않는다 (응답은 같음)")
    void requestForUnknownOrInactive() {
        given(memberRepository.findByEmail("none@nova.com")).willReturn(Optional.empty());
        service.request("none@nova.com");

        member.update("홍길동", Gender.MALE, MemberStatus.INACTIVE, MemberRole.USER);
        given(memberRepository.findByEmail("hong@nova.com")).willReturn(Optional.of(member));
        service.request("hong@nova.com");

        then(passwordResetTokenRepository).should(never()).save(any());
        then(eventPublisher).should(never()).publishEvent(any());
    }

    @Test
    @DisplayName("확인: 비밀번호 변경 + 잠금 해제 + 토큰 삭제 + 모든 기기 로그아웃")
    void confirm() {
        PasswordResetToken token = new PasswordResetToken(1L, HashUtils.sha256Hex("raw"), NOW.plusMinutes(10));
        given(passwordResetTokenRepository.findByTokenHash(HashUtils.sha256Hex("raw")))
                .willReturn(Optional.of(token));
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(passwordEncoder.encode("newPassword1!")).willReturn("{bcrypt}new");
        member.recordLoginFailure(1, NOW.plusMinutes(15)); // 잠긴 상태
        int versionBefore = member.getTokenVersion();

        service.confirm(new PasswordResetConfirmRequest("raw", "newPassword1!"));

        assertThat(member.getPassword()).isEqualTo("{bcrypt}new");
        assertThat(member.isLoginLocked(NOW)).isFalse();
        assertThat(member.getTokenVersion()).isEqualTo(versionBefore + 1);
        then(passwordResetTokenRepository).should().delete(token);
        then(passwordResetTokenRepository).should().deleteAllByMemberId(1L);
        then(refreshTokenRepository).should().deleteAllByMemberId(1L);
    }

    @Test
    @DisplayName("확인: 없는(또는 이미 쓴) 토큰이면 A008")
    void confirmInvalid() {
        given(passwordResetTokenRepository.findByTokenHash(any())).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirm(new PasswordResetConfirmRequest("raw", "newPassword1!")))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(AuthErrorCode.INVALID_RESET_TOKEN));
    }

    @Test
    @DisplayName("확인: 만료된 토큰이면 지우고 A009, 비밀번호는 그대로")
    void confirmExpired() {
        PasswordResetToken token = new PasswordResetToken(1L, HashUtils.sha256Hex("raw"), NOW);
        given(passwordResetTokenRepository.findByTokenHash(any())).willReturn(Optional.of(token));

        assertThatThrownBy(() -> service.confirm(new PasswordResetConfirmRequest("raw", "newPassword1!")))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(AuthErrorCode.EXPIRED_RESET_TOKEN));
        then(passwordResetTokenRepository).should().delete(token);
        assertThat(member.getPassword()).isEqualTo("{bcrypt}old");
    }

    @Test
    @DisplayName("확인: 회원이 비활성이면 A008")
    void confirmInactiveMember() {
        PasswordResetToken token = new PasswordResetToken(1L, HashUtils.sha256Hex("raw"), NOW.plusMinutes(10));
        given(passwordResetTokenRepository.findByTokenHash(any())).willReturn(Optional.of(token));
        member.update("홍길동", Gender.MALE, MemberStatus.INACTIVE, MemberRole.USER);
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> service.confirm(new PasswordResetConfirmRequest("raw", "newPassword1!")))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(AuthErrorCode.INVALID_RESET_TOKEN));
        assertThat(member.getPassword()).isEqualTo("{bcrypt}old");
    }

    @Test
    @DisplayName("설정 기본값")
    void propertiesDefaults() {
        PasswordResetProperties props = new PasswordResetProperties(null, " ");
        assertThat(props.tokenTtl()).isEqualTo(Duration.ofMinutes(30));
        assertThat(props.url()).isEqualTo("http://localhost:3000/password-reset");
    }

    @Test
    @DisplayName("요청 DTO 의 toString 에 토큰·비밀번호가 나오지 않는다")
    void confirmRequestToString() {
        assertThat(new PasswordResetConfirmRequest("secret-token", "secret-pw").toString())
                .doesNotContain("secret-token")
                .doesNotContain("secret-pw");
    }
}
