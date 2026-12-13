package com.nova.base.domain.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class TokenVersionValidatorTest {

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private TokenVersionValidator validator;

    private Member member;

    @BeforeEach
    void setUp() {
        member = Member.builder()
                .email("a@nova.com")
                .password("{noop}x")
                .name("홍길동")
                .gender(Gender.MALE)
                .build();
    }

    private Jwt jwt(Object version) {
        Jwt.Builder builder = Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .subject(member.getUuid().toString())
                .issuedAt(Instant.now());
        if (version != null) {
            builder.claim("ver", version);
        }
        return builder.build();
    }

    @Test
    @DisplayName("버전이 같으면 통과")
    void sameVersion() {
        given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));

        assertThat(validator.validate(jwt(0)).hasErrors()).isFalse();
    }

    @Test
    @DisplayName("비밀번호 변경 등으로 버전이 오르면 예전 토큰은 거부")
    void revoked() {
        member.changePassword("{noop}new");
        given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));

        assertThat(validator.validate(jwt(0)).hasErrors()).isTrue();
        assertThat(validator.validate(jwt(1)).hasErrors()).isFalse();
    }

    @Test
    @DisplayName("ver 가 없는 예전 토큰은 버전 0 으로 본다")
    void missingClaim() {
        given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));

        assertThat(validator.validate(jwt(null)).hasErrors()).isFalse();
    }

    @Test
    @DisplayName("없는(탈퇴한) 회원·비활성 회원·잘못된 sub 는 거부")
    void unknownOrInactive() {
        given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.empty());
        assertThat(validator.validate(jwt(0)).hasErrors()).isTrue();

        member.update("홍길동", Gender.MALE, MemberStatus.INACTIVE, MemberRole.USER);
        given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));
        assertThat(validator.validate(jwt(member.getTokenVersion())).hasErrors())
                .isTrue();

        Jwt badSub = Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .subject("not-uuid")
                .build();
        assertThat(validator.validate(badSub).hasErrors()).isTrue();
    }

    @Test
    @DisplayName("권한·상태가 바뀔 때만 버전이 오른다 (이름만 바꾸면 그대로)")
    void versionBumpsOnlyOnRoleOrStatusChange() {
        member.update("이름만", Gender.MALE, MemberStatus.ACTIVE, MemberRole.USER);
        assertThat(member.getTokenVersion()).isZero();

        member.update("이름만", Gender.MALE, MemberStatus.ACTIVE, MemberRole.ADMIN);
        assertThat(member.getTokenVersion()).isEqualTo(1);
    }
}
