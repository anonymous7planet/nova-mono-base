package com.nova.base.domain.member.service;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberResponse;
import com.nova.base.domain.member.dto.MemberSearchRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.event.MemberDeletedEvent;
import com.nova.base.domain.member.exception.MemberErrorCode;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.global.common.response.PageResponse;
import com.nova.base.global.exception.DuplicateException;
import com.nova.base.global.exception.NotFoundException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "id");

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public MemberResponse create(MemberCreateRequest request) {
        if (memberRepository.existsByEmail(request.email())) {
            throw new DuplicateException(MemberErrorCode.DUPLICATE_EMAIL);
        }
        Member saved = memberRepository.save(request.toEntity(passwordEncoder.encode(request.password())));
        return MemberResponse.from(saved);
    }

    public MemberResponse get(UUID uuid) {
        return MemberResponse.from(findMember(uuid));
    }

    public PageResponse<MemberResponse> search(MemberSearchRequest request) {
        Pageable pageable = request.toPageable(DEFAULT_SORT);
        Page<Member> page = request.hasKeyword()
                ? memberRepository.findByNameContainingOrEmailContaining(
                        request.trimmedKeyword(), request.trimmedKeyword(), pageable)
                : memberRepository.findAll(pageable);
        return PageResponse.from(page.map(MemberResponse::from));
    }

    @Transactional
    public MemberResponse update(UUID uuid, MemberUpdateRequest request) {
        Member member = findMember(uuid);
        member.update(request.name(), request.gender(), request.status(), request.role());
        // 수정일시·수정자는 DB 반영(flush) 시점에 채워지므로, 응답 전에 반영한다
        memberRepository.flush();
        return MemberResponse.from(member);
    }

    /** 관리자: 로그인 잠금 해제 (실패 횟수도 초기화) */
    @Transactional
    public MemberResponse unlockLogin(UUID uuid) {
        Member member = findMember(uuid);
        member.resetLoginFailure();
        memberRepository.flush();
        return MemberResponse.from(member);
    }

    /**
     * 회원 삭제 (Soft Delete). 관리자 삭제·본인 탈퇴 모두 여기를 거친다.
     * <ol>
     *     <li>개인정보 비식별화 → DB 반영(flush). 삭제 예정 엔티티의 변경은 Hibernate 가 버리므로 먼저 반영한다</li>
     *     <li>deleted_at 기록</li>
     *     <li>{@link MemberDeletedEvent} 발행 → 다른 도메인 후처리 (예: Refresh Token 삭제)</li>
     * </ol>
     */
    @Transactional
    public void delete(UUID uuid) {
        Member member = findMember(uuid);
        member.anonymize();
        memberRepository.flush();
        memberRepository.delete(member);
        eventPublisher.publishEvent(new MemberDeletedEvent(member.getId(), member.getUuid()));
    }

    /** 외부 ID(UUID) 로 회원 조회. 없으면 NotFoundException(M001) */
    public Member findMember(UUID uuid) {
        return memberRepository
                .findByUuid(uuid)
                .orElseThrow(() -> new NotFoundException(MemberErrorCode.MEMBER_NOT_FOUND));
    }
}
