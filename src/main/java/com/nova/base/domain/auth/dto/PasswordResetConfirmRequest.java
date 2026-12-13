package com.nova.base.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "비밀번호 재설정 (메일 링크의 토큰 + 새 비밀번호)")
public record PasswordResetConfirmRequest(
        @Schema(description = "메일 링크의 token 값") @NotBlank(message = "토큰은 필수입니다.")
        String token,

        @Schema(description = "새 비밀번호 (8~64자)", example = "newPassword5678!")
        @NotBlank(message = "새 비밀번호는 필수입니다.")
        @Size(min = 8, max = 64, message = "비밀번호는 8~64자여야 합니다.")
        String newPassword) {

    /** 로그에 토큰·비밀번호가 찍히지 않도록 */
    @Override
    public String toString() {
        return "PasswordResetConfirmRequest[token=****, newPassword=****]";
    }
}
