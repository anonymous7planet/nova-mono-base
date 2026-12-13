package com.nova.base.domain.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberResponse;
import com.nova.base.domain.member.dto.MemberSearchRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.event.MemberDeletedEvent;
import com.nova.base.domain.member.exception.MemberErrorCode;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.repository.MemberSearchCondition;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.common.response.PageResponse;
import com.nova.base.global.exception.BusinessException;
import com.nova.base.global.exception.DuplicateException;
import com.nova.base.global.exception.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * MemberService 단위 테스트. Repository 는 Mockito 가짜 객체로 대신한다(DB 없이 빠르게 실행).
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private MemberService memberService;

    private static Member member(Long id) {
        Member member = Member.builder()
                .email("hong@nova.com")
                .password("{bcrypt}encoded")
                .name("홍길동")
                .gender(Gender.MALE)
                .build();
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    @Nested
    @DisplayName("회원 등록")
    class Create {

        @Test
        @DisplayName("성공: 비밀번호는 암호화해서 저장, 상태 ACTIVE·권한 USER")
        void success() {
            MemberCreateRequest request = new MemberCreateRequest("hong@nova.com", "password1234!", "홍길동", Gender.MALE);
            given(memberRepository.existsByEmail("hong@nova.com")).willReturn(false);
            given(passwordEncoder.encode("password1234!")).willReturn("{bcrypt}encoded");
            given(memberRepository.save(any(Member.class))).willAnswer(invocation -> invocation.getArgument(0));

            MemberResponse response = memberService.create(request);

            assertThat(response.uuid()).isNotNull();
            assertThat(response.status()).isEqualTo(MemberStatus.ACTIVE);
            assertThat(response.role()).isEqualTo(MemberRole.USER);
            then(memberRepository)
                    .should()
                    .save(org.mockito.ArgumentMatchers.argThat(
                            m -> m.getPassword().equals("{bcrypt}encoded")));
        }

        @Test
        @DisplayName("실패: 이메일 중복이면 DuplicateException(M002)")
        void duplicateEmail() {
            MemberCreateRequest request = new MemberCreateRequest("hong@nova.com", "password1234!", "홍길동", Gender.MALE);
            given(memberRepository.existsByEmail("hong@nova.com")).willReturn(true);

            assertThatThrownBy(() -> memberService.create(request))
                    .isInstanceOf(DuplicateException.class)
                    .extracting(e -> ((BusinessException) e).getErrorCode())
                    .isEqualTo(MemberErrorCode.DUPLICATE_EMAIL);
            then(memberRepository).should(never()).save(any());
        }
    }

    @Nested
    @DisplayName("회원 조회")
    class Get {

        @Test
        @DisplayName("성공")
        void success() {
            Member member = member(1L);
            given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));

            assertThat(memberService.get(member.getUuid()).email()).isEqualTo("hong@nova.com");
        }

        @Test
        @DisplayName("실패: 없으면 NotFoundException(M001)")
        void notFound() {
            UUID unknown = UUID.randomUUID();
            given(memberRepository.findByUuid(unknown)).willReturn(Optional.empty());

            assertThatThrownBy(() -> memberService.get(unknown))
                    .isInstanceOf(NotFoundException.class)
                    .extracting(e -> ((BusinessException) e).getErrorCode())
                    .isEqualTo(MemberErrorCode.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("목록: 요청을 검색 조건으로 바꿔 넘기고, 기본 정렬은 id 내림차순")
        void search() {
            MemberSearchRequest request = new MemberSearchRequest();
            request.setKeyword(" 홍 ");
            request.setStatus(MemberStatus.ACTIVE);
            given(memberRepository.search(any(), any(Pageable.class)))
                    .willReturn(new PageImpl<>(List.of(member(1L)), PageRequest.of(0, 20), 1));

            PageResponse<MemberResponse> result = memberService.search(request);

            assertThat(result.content()).hasSize(1);
            assertThat(result.page()).isEqualTo(1);
            assertThat(result.totalElements()).isEqualTo(1);

            ArgumentCaptor<MemberSearchCondition> condition = ArgumentCaptor.forClass(MemberSearchCondition.class);
            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            then(memberRepository).should().search(condition.capture(), pageable.capture());
            assertThat(condition.getValue()).isEqualTo(new MemberSearchCondition("홍", MemberStatus.ACTIVE, null, null));
            assertThat(pageable.getValue().getSort().getOrderFor("id").isDescending())
                    .isTrue();
        }
    }

    @Test
    @DisplayName("회원 수정: 이름·성별·상태·권한이 바뀐다")
    void update() {
        Member member = member(1L);
        given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));

        MemberResponse response = memberService.update(
                member.getUuid(),
                new MemberUpdateRequest("김길동", Gender.FEMALE, MemberStatus.INACTIVE, MemberRole.ADMIN));

        assertThat(response.role()).isEqualTo(MemberRole.ADMIN);
        assertThat(response.name()).isEqualTo("김길동");
        assertThat(response.gender()).isEqualTo(Gender.FEMALE);
        assertThat(response.status()).isEqualTo(MemberStatus.INACTIVE);
    }

    @Test
    @DisplayName("회원 삭제: 개인정보 비식별화 → 반영 → Soft Delete → 삭제 이벤트 발행 (이 순서)")
    void delete() {
        Member member = member(1L);
        given(memberRepository.findByUuid(member.getUuid())).willReturn(Optional.of(member));

        memberService.delete(member.getUuid());

        assertThat(member.getEmail()).isEqualTo("deleted-" + member.getUuid() + "@withdrawn.invalid");
        assertThat(member.getName()).isEqualTo("탈퇴회원");
        assertThat(member.getPassword()).isEmpty();
        assertThat(member.getStatus()).isEqualTo(MemberStatus.INACTIVE);

        InOrder inOrder = inOrder(memberRepository, eventPublisher);
        inOrder.verify(memberRepository).flush();
        inOrder.verify(memberRepository).delete(member);
        inOrder.verify(eventPublisher).publishEvent(new MemberDeletedEvent(1L, member.getUuid()));
    }
}
