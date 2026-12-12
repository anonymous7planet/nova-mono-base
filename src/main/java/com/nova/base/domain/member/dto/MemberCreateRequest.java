package com.nova.base.domain.member.dto;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.type.Gender;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "회원 등록 요청")
public record MemberCreateRequest(
        @Schema(description = "이메일", example = "hong@nova.com")
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 100, message = "이메일은 100자 이하여야 합니다.")
        String email,

        @Schema(description = "비밀번호 (8~64자)", example = "password1234!")
        @NotBlank(message = "비밀번호는 필수입니다.")
        @Size(min = 8, max = 64, message = "비밀번호는 8~64자여야 합니다.")
        String password,

        @Schema(description = "이름", example = "홍길동")
        @NotBlank(message = "이름은 필수입니다.")
        @Size(max = 50, message = "이름은 50자 이하여야 합니다.")
        String name,

        @Schema(description = "성별 (공통코드 Gender)", example = "MALE")
        @NotNull(message = "성별은 필수입니다.")
        Gender gender
) {
    /** @param encodedPassword 암호화된 비밀번호 */
    public Member toEntity(String encodedPassword) {
        return Member.builder()
                .email(email)
                .password(encodedPassword)
                .name(name)
                .gender(gender)
                .build();
    }
}
