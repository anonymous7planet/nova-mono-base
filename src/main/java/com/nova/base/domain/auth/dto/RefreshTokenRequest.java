package com.nova.base.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Refresh Token 요청 (재발급·로그아웃)")
public record RefreshTokenRequest(
        @Schema(description = "로그인 때 받은 refreshToken")
        @NotBlank(message = "refreshToken 은 필수입니다.")
        String refreshToken
) {
    @Override
    public String toString() {
        return "RefreshTokenRequest[refreshToken=****]";
    }
}
