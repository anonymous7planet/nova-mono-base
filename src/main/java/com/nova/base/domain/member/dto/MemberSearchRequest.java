package com.nova.base.domain.member.dto;

import com.nova.base.domain.member.repository.MemberSearchCondition;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.common.request.SearchRequestDto;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 회원 목록 검색 요청 = 공통 검색 요청(페이징 + keyword) + 회원 전용 조건.
 * 조건은 모두 선택 사항이며, 보낸 조건만 적용된다.
 */
@Getter
@Setter
public class MemberSearchRequest extends SearchRequestDto {

    @Schema(description = "상태 (ACTIVE / INACTIVE)", example = "ACTIVE")
    private MemberStatus status;

    @Schema(description = "권한 (USER / ADMIN)", example = "USER")
    private MemberRole role;

    @Schema(description = "성별 (MALE / FEMALE)", example = "MALE")
    private Gender gender;

    public MemberSearchCondition toCondition() {
        return new MemberSearchCondition(trimmedKeyword(), status, role, gender);
    }
}
