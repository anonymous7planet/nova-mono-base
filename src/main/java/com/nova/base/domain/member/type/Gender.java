package com.nova.base.domain.member.type;

import com.nova.base.global.common.code.AbstractCommonCodeConverter;
import com.nova.base.global.common.code.CommonCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 공통코드 예시: 성별 */
@Getter
@RequiredArgsConstructor
public enum Gender implements CommonCode {

    MALE("M", "남성"),
    FEMALE("F", "여성");

    private final String code;
    private final String description;

    /** DB 에는 code(M/F) 로 저장 */
    @jakarta.persistence.Converter
    public static class JpaConverter extends AbstractCommonCodeConverter<Gender> {
        public JpaConverter() {
            super(Gender.class);
        }
    }
}
