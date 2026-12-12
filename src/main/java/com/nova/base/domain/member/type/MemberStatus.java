package com.nova.base.domain.member.type;

import com.nova.base.global.common.code.AbstractCommonCodeConverter;
import com.nova.base.global.common.code.CommonCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 공통코드 예시: 회원 상태 */
@Getter
@RequiredArgsConstructor
public enum MemberStatus implements CommonCode {

    ACTIVE("ACTIVE", "활성"),
    INACTIVE("INACTIVE", "비활성");

    private final String code;
    private final String description;

    @jakarta.persistence.Converter
    public static class JpaConverter extends AbstractCommonCodeConverter<MemberStatus> {
        public JpaConverter() {
            super(MemberStatus.class);
        }
    }
}
