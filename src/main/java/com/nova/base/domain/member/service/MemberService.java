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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "id");

    private final MemberRepository memberRepository;

    @Transactional
    public MemberResponse create(MemberCreateRequest request) {
        if (memberRepository.existsByEmail(request.email())) {
            throw new DuplicateException(MemberErrorCode.DUPLICATE_EMAIL);
        }
        Member saved = memberRepository.save(request.toEntity());
        return MemberResponse.from(saved);
    }

    public MemberResponse get(Long id) {
        return MemberResponse.from(findMember(id));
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
    public MemberResponse update(Long id, MemberUpdateRequest request) {
        Member member = findMember(id);
        member.update(request.name(), request.gender(), request.status());
        return MemberResponse.from(member);
    }

    @Transactional
    public void delete(Long id) {
        memberRepository.delete(findMember(id));
    }

    private Member findMember(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(MemberErrorCode.MEMBER_NOT_FOUND));
    }
}
