package com.nova.base.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.nova.base.domain.auth.dto.LoginRequest;
import com.nova.base.domain.auth.dto.PasswordChangeRequest;
import com.nova.base.domain.auth.dto.TokenResponse;
import com.nova.base.domain.auth.dto.WithdrawRequest;
import com.nova.base.domain.auth.entity.RefreshToken;
import com.nova.base.domain.auth.exception.AuthErrorCode;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.service.MemberService;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.exception.BusinessException;
import com.nova.base.global.security.jwt.JwtProperties;
import com.nova.base.global.security.jwt.JwtTokenProvider;
import com.nova.base.global.util.HashUtils;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * AuthService 단위 테스트. 시간은 고정 Clock 으로 제어한다.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-12T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final LocalDateTime NOW_LDT = LocalDateTime.now(CLOCK);

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private MemberService memberService;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    private AuthService authService;
    private Member member;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties("nova", null, null, Duration.ofMinutes(30), Duration.ofDays(14), null);
        authService = new AuthService(
                memberRepository,
                memberService,
                refreshTokenRepository,
                passwordEncoder,
                jwtTokenProvider,
                props,
                new LoginLockProperties(3, Duration.ofMinutes(15)),
                CLOCK);
        member = Member.builder()
                .email("hong@nova.com")
                .password("{bcrypt}x")
                .name("홍길동")
                .gender(Gender.MALE)
                .role(MemberRole.USER)
                .build();
        ReflectionTestUtils.setField(member, "id", 1L);
    }

    private static AuthErrorCode errorCodeOf(Throwable e) {
        return (AuthErrorCode) ((BusinessException) e).getErrorCode();
    }

    private void givenAccessToken() {
        given(jwtTokenProvider.createAccessToken(anyString(), anyString(), any(), any()))
                .willReturn("access.jwt");
        given(jwtTokenProvider.accessTokenTtlSeconds()).willReturn(1800L);
    }

    @Nested
    @DisplayName("로그인")
    class Login {

        @Test
        @DisplayName("성공: Access Token 의 sub 는 회원 UUID, Refresh Token 은 해시로 저장")
        void success() {
            given(memberRepository.findByEmail("hong@nova.com")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("pw", "{bcrypt}x")).willReturn(true);
            givenAccessToken();

            TokenResponse response = authService.login(new LoginRequest("hong@nova.com", "pw"));

            assertThat(response.tokenType()).isEqualTo("Bearer");
            assertThat(response.accessToken()).isEqualTo("access.jwt");
            assertThat(response.refreshTokenExpiresIn())
                    .isEqualTo(Duration.ofDays(14).toSeconds());
            then(jwtTokenProvider)
                    .should()
                    .createAccessToken(member.getUuid().toString(), "hong@nova.com", List.of("USER"), Map.of("ver", 0));

            ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
            then(refreshTokenRepository).should().save(saved.capture());
            assertThat(saved.getValue().getTokenHash()).isEqualTo(HashUtils.sha256Hex(response.refreshToken()));
            assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW_LDT.plusDays(14));
        }

        @Test
        @DisplayName("실패: 비밀번호 불일치 → A001")
        void wrongPassword() {
            given(memberRepository.findByEmail("hong@nova.com")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("bad", "{bcrypt}x")).willReturn(false);

            assertThatThrownBy(() -> authService.login(new LoginRequest("hong@nova.com", "bad")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.INVALID_CREDENTIALS));
        }

        @Test
        @DisplayName("실패: 없는 이메일도 같은 메시지(A001) — 가입 여부를 알려 주지 않음")
        void unknownEmail() {
            given(memberRepository.findByEmail("none@nova.com")).willReturn(Optional.empty());

            assertThatThrownBy(() -> authService.login(new LoginRequest("none@nova.com", "pw")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.INVALID_CREDENTIALS));
        }

        @Test
        @DisplayName("실패: 비활성 회원 → A004")
        void inactive() {
            member.update("홍길동", Gender.MALE, MemberStatus.INACTIVE, MemberRole.USER);
            given(memberRepository.findByEmail("hong@nova.com")).willReturn(Optional.of(member));
            given(passwordEncoder.matches("pw", "{bcrypt}x")).willReturn(true);

            assertThatThrownBy(() -> authService.login(new LoginRequest("hong@nova.com", "pw")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.INACTIVE_MEMBER));
        }
    }

    @Nested
    @DisplayName("로그인 실패 잠금 (3회 실패 시 15분)")
    class LoginLock {

        private void failOnce() {
            assertThatThrownBy(() -> authService.login(new LoginRequest("hong@nova.com", "bad")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.INVALID_CREDENTIALS));
        }

        @BeforeEach
        void setUp() {
            given(memberRepository.findByEmail("hong@nova.com")).willReturn(Optional.of(member));
        }

        @Test
        @DisplayName("실패할 때마다 횟수가 쌓이고, 3번째 실패에서 잠긴다")
        void lockAfterMaxAttempts() {
            given(passwordEncoder.matches("bad", "{bcrypt}x")).willReturn(false);

            failOnce();
            failOnce();
            assertThat(member.getLoginFailCount()).isEqualTo(2);
            assertThat(member.isLoginLocked(NOW_LDT)).isFalse();

            failOnce();
            assertThat(member.isLoginLocked(NOW_LDT)).isTrue();
            assertThat(member.getLockedUntil()).isEqualTo(NOW_LDT.plusMinutes(15));
            assertThat(member.getLoginFailCount()).isZero();
        }

        @Test
        @DisplayName("잠긴 동안에는 비밀번호가 맞아도 423 A005, 비밀번호 확인도 하지 않음")
        void lockedRejectsEvenCorrectPassword() {
            member.recordLoginFailure(1, NOW_LDT.plusMinutes(15));

            assertThatThrownBy(() -> authService.login(new LoginRequest("hong@nova.com", "pw")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.LOGIN_LOCKED));
            then(passwordEncoder).should(never()).matches(anyString(), anyString());
        }

        @Test
        @DisplayName("잠금 시간이 지나면 다시 로그인할 수 있고, 성공하면 기록이 초기화된다")
        void unlockAfterDuration() {
            member.recordLoginFailure(1, NOW_LDT); // 잠금 해제 시각 = 지금 → 이미 풀림
            given(passwordEncoder.matches("pw", "{bcrypt}x")).willReturn(true);
            givenAccessToken();

            authService.login(new LoginRequest("hong@nova.com", "pw"));

            assertThat(member.getLockedUntil()).isNull();
            assertThat(member.getLoginFailCount()).isZero();
        }

        @Test
        @DisplayName("성공하면 그동안 쌓인 실패 횟수가 0 으로 돌아간다")
        void successResetsCount() {
            given(passwordEncoder.matches("bad", "{bcrypt}x")).willReturn(false);
            given(passwordEncoder.matches("pw", "{bcrypt}x")).willReturn(true);
            givenAccessToken();

            failOnce();
            failOnce();
            authService.login(new LoginRequest("hong@nova.com", "pw"));

            assertThat(member.getLoginFailCount()).isZero();
        }
    }

    @Test
    @DisplayName("잠금 설정: max-attempts 가 1 미만이면 시작 실패")
    void invalidLockProperties() {
        assertThatThrownBy(() -> new LoginLockProperties(0, Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Nested
    @DisplayName("비밀번호 변경")
    class ChangePassword {

        @BeforeEach
        void setUp() {
            given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));
        }

        @Test
        @DisplayName("성공: 새 비밀번호를 암호화해 저장하고 모든 Refresh Token 폐기")
        void success() {
            given(passwordEncoder.matches("old-pw", "{bcrypt}x")).willReturn(true);
            given(passwordEncoder.matches("new-pw", "{bcrypt}x")).willReturn(false);
            given(passwordEncoder.encode("new-pw")).willReturn("{bcrypt}new");

            authService.changePassword(member.getUuid(), new PasswordChangeRequest("old-pw", "new-pw"));

            assertThat(member.getPassword()).isEqualTo("{bcrypt}new");
            then(refreshTokenRepository).should().deleteAllByMemberId(1L);
        }

        @Test
        @DisplayName("실패: 현재 비밀번호가 틀림 → A006")
        void wrongCurrent() {
            given(passwordEncoder.matches("bad", "{bcrypt}x")).willReturn(false);

            assertThatThrownBy(() ->
                            authService.changePassword(member.getUuid(), new PasswordChangeRequest("bad", "new-pw")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.PASSWORD_MISMATCH));
            assertThat(member.getPassword()).isEqualTo("{bcrypt}x");
        }

        @Test
        @DisplayName("실패: 새 비밀번호가 현재와 같음 → A007")
        void samePassword() {
            given(passwordEncoder.matches("same-pw", "{bcrypt}x")).willReturn(true);

            assertThatThrownBy(() -> authService.changePassword(
                            member.getUuid(), new PasswordChangeRequest("same-pw", "same-pw")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.SAME_PASSWORD));
            then(refreshTokenRepository).should(never()).deleteAllByMemberId(any());
        }
    }

    @Nested
    @DisplayName("회원 탈퇴")
    class Withdraw {

        @BeforeEach
        void setUp() {
            given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));
        }

        @Test
        @DisplayName("성공: 비밀번호 확인 후 회원 삭제(Soft Delete)를 MemberService 에 맡김")
        void success() {
            given(passwordEncoder.matches("pw", "{bcrypt}x")).willReturn(true);

            authService.withdraw(member.getUuid(), new WithdrawRequest("pw"));

            then(memberService).should().delete(member.getUuid());
        }

        @Test
        @DisplayName("실패: 비밀번호가 틀리면 삭제하지 않음 → A006")
        void wrongPassword() {
            given(passwordEncoder.matches("bad", "{bcrypt}x")).willReturn(false);

            assertThatThrownBy(() -> authService.withdraw(member.getUuid(), new WithdrawRequest("bad")))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.PASSWORD_MISMATCH));
            then(memberService).should(never()).delete(any());
        }
    }

    @Nested
    @DisplayName("토큰 재발급")
    class Refresh {

        @Test
        @DisplayName("성공: 기존 토큰은 삭제하고 새 토큰 발급 (Rotation)")
        void success() {
            RefreshToken old = new RefreshToken(1L, HashUtils.sha256Hex("old"), NOW_LDT.plusDays(1));
            given(refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex("old")))
                    .willReturn(Optional.of(old));
            given(memberRepository.findById(1L)).willReturn(Optional.of(member));
            givenAccessToken();

            TokenResponse response = authService.refresh("old");

            then(refreshTokenRepository).should().delete(old);
            assertThat(response.refreshToken()).isNotEqualTo("old");
        }

        @Test
        @DisplayName("실패: 없는(또는 이미 사용한) 토큰 → A002")
        void unknown() {
            given(refreshTokenRepository.findByTokenHash(anyString())).willReturn(Optional.empty());

            assertThatThrownBy(() -> authService.refresh("nope"))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.INVALID_REFRESH_TOKEN));
        }

        @Test
        @DisplayName("실패: 만료된 토큰 → A003, 토큰은 삭제됨")
        void expired() {
            RefreshToken old = new RefreshToken(1L, HashUtils.sha256Hex("old"), NOW_LDT.minusSeconds(1));
            given(refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex("old")))
                    .willReturn(Optional.of(old));

            assertThatThrownBy(() -> authService.refresh("old"))
                    .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(AuthErrorCode.EXPIRED_REFRESH_TOKEN));
            then(refreshTokenRepository).should().delete(old);
            then(jwtTokenProvider).should(never()).createAccessToken(any(), any(), any(), any());
        }
    }

    @Nested
    @DisplayName("로그아웃")
    class Logout {

        @Test
        @DisplayName("본인 토큰이면 삭제")
        void own() {
            RefreshToken token = new RefreshToken(1L, HashUtils.sha256Hex("rt"), NOW_LDT.plusDays(1));
            given(refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex("rt")))
                    .willReturn(Optional.of(token));
            given(memberRepository.findById(1L)).willReturn(Optional.of(member));

            authService.logout(member.getUuid(), "rt");

            then(refreshTokenRepository).should().delete(token);
        }

        @Test
        @DisplayName("다른 사람 토큰이면 삭제하지 않음")
        void others() {
            RefreshToken token = new RefreshToken(1L, HashUtils.sha256Hex("rt"), NOW_LDT.plusDays(1));
            given(refreshTokenRepository.findByTokenHash(HashUtils.sha256Hex("rt")))
                    .willReturn(Optional.of(token));
            given(memberRepository.findById(1L)).willReturn(Optional.of(member));

            authService.logout(UUID.randomUUID(), "rt");

            then(refreshTokenRepository).should(never()).delete(any());
        }
    }
}
