package com.nova.base.domain.member.type;

import com.nova.base.global.common.code.AbstractCommonCodeConverter;
import com.nova.base.global.common.code.CommonCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 공통코드: 회원 권한. 토큰의 roles 클레임에 들어가고, 스프링 권한은 ROLE_ 접두어가 붙는다. */
@Getter
@RequiredArgsConstructor
public enum MemberRole implements CommonCode {

    USER("USER", "일반 사용자"),
    ADMIN("ADMIN", "관리자");

    private final String code;
    private final String description;

    @jakarta.persistence.Converter
    public static class JpaConverter extends AbstractCommonCodeConverter<MemberRole> {
        public JpaConverter() {
            super(MemberRole.class);
        }
    }
}
