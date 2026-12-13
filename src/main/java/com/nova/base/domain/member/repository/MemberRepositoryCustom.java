package com.nova.base.domain.member.repository;

import com.nova.base.domain.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** QueryDSL 로 구현하는 회원 조회 (구현: {@link MemberRepositoryCustomImpl}) */
public interface MemberRepositoryCustom {

    /** 조건 검색 + 페이징. 정렬 가능 필드: id, email, name, createdAt, updatedAt */
    Page<Member> search(MemberSearchCondition condition, Pageable pageable);
}
