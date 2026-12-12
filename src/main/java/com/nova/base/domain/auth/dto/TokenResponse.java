package com.nova.base.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 토큰 발급 응답.
 *
 * @param accessTokenExpiresIn  Access Token 유효시간(초)
 * @param refreshTokenExpiresIn Refresh Token 유효시간(초)
 */
@Schema(description = "토큰 발급 응답")
public record TokenResponse(
        @Schema(example = "Bearer") String tokenType,
        String accessToken,
        @Schema(example = "1800") long accessTokenExpiresIn,
        String refreshToken,
        @Schema(example = "1209600") long refreshTokenExpiresIn
) {
    public static TokenResponse bearer(String accessToken, long accessTtl, String refreshToken, long refreshTtl) {
        return new TokenResponse("Bearer", accessToken, accessTtl, refreshToken, refreshTtl);
    }
}
