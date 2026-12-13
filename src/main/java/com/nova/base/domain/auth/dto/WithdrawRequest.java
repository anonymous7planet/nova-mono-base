package com.nova.base.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "회원 탈퇴 요청 (본인 확인용 비밀번호)")
public record WithdrawRequest(
        @Schema(description = "현재 비밀번호", example = "password1234!") @NotBlank(message = "비밀번호는 필수입니다.")
        String password) {

    /** 로그에 비밀번호가 찍히지 않도록 */
    @Override
    public String toString() {
        return "WithdrawRequest[password=****]";
    }
}
