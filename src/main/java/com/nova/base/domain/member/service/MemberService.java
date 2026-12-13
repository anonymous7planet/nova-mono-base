package com.nova.base.domain.member.service;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberResponse;
import com.nova.base.domain.member.dto.MemberSearchRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.exception.MemberErrorCode;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.global.common.response.PageResponse;
import com.nova.base.global.exception.DuplicateException;
import com.nova.base.global.exception.NotFoundException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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

    @Transactional
    public void delete(UUID uuid) {
        memberRepository.delete(findMember(uuid));
    }

    /** 외부 ID(UUID) 로 회원 조회. 없으면 NotFoundException(M001) */
    public Member findMember(UUID uuid) {
        return memberRepository
                .findByUuid(uuid)
                .orElseThrow(() -> new NotFoundException(MemberErrorCode.MEMBER_NOT_FOUND));
    }
}
