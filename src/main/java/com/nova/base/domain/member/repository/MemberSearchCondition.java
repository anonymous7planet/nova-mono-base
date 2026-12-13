package com.nova.base.domain.member.repository;

import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;

/**
 * 회원 검색 조건. 값이 null 이면 그 조건은 무시한다(동적 쿼리).
 *
 * @param keyword 이름 또는 이메일에 포함된 글자
 */
public record MemberSearchCondition(String keyword, MemberStatus status, MemberRole role, Gender gender) {

    public static MemberSearchCondition empty() {
        return new MemberSearchCondition(null, null, null, null);
    }
}
