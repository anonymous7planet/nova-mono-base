package com.nova.base.domain.member.dto;

import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "회원 수정 요청")
public record MemberUpdateRequest(
        @Schema(description = "이름", example = "홍길동")
        @NotBlank(message = "이름은 필수입니다.")
        @Size(max = 50, message = "이름은 50자 이하여야 합니다.")
        String name,

        @Schema(description = "성별 (공통코드 Gender)", example = "FEMALE")
        @NotNull(message = "성별은 필수입니다.")
        Gender gender,

        @Schema(description = "상태 (공통코드 MemberStatus)", example = "ACTIVE")
        @NotNull(message = "상태는 필수입니다.")
        MemberStatus status,

        @Schema(description = "권한 (공통코드 MemberRole)", example = "USER")
        @NotNull(message = "권한은 필수입니다.")
        MemberRole role
) {
}
