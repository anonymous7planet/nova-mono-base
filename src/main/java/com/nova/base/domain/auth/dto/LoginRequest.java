package com.nova.base.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "로그인 요청")
public record LoginRequest(
        @Schema(description = "이메일", example = "hong@nova.com")
        @NotBlank(message = "이메일은 필수입니다.")
        String email,

        @Schema(description = "비밀번호", example = "password1234!")
        @NotBlank(message = "비밀번호는 필수입니다.")
        String password
) {
    /** 로그에 비밀번호가 찍히지 않도록 */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=****]";
    }
}
