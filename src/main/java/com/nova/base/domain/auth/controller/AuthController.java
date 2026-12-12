package com.nova.base.domain.auth.controller;

import com.nova.base.domain.auth.dto.LoginRequest;
import com.nova.base.domain.auth.dto.RefreshTokenRequest;
import com.nova.base.domain.auth.dto.TokenResponse;
import com.nova.base.domain.auth.service.AuthService;
import com.nova.base.domain.member.dto.MemberResponse;
import com.nova.base.domain.member.service.MemberService;
import com.nova.base.global.common.response.ApiResponse;
import com.nova.base.global.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "로그인 · 토큰 재발급 · 로그아웃")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final MemberService memberService;

    @Operation(summary = "로그인", description = "Access Token + Refresh Token 발급")
    @SecurityRequirements // 인증 불필요
    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@RequestBody @Valid LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @Operation(summary = "토큰 재발급", description = "Refresh Token 으로 새 토큰 쌍 발급. 사용한 Refresh Token 은 폐기됨")
    @SecurityRequirements
    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(@RequestBody @Valid RefreshTokenRequest request) {
        return ApiResponse.ok(authService.refresh(request.refreshToken()));
    }

    @Operation(summary = "로그아웃", description = "Refresh Token 폐기 (Access Token 필요)")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestBody @Valid RefreshTokenRequest request) {
        authService.logout(SecurityUtils.currentMemberUuid(), request.refreshToken());
        return ApiResponse.ok();
    }

    @Operation(summary = "내 정보 조회")
    @GetMapping("/me")
    public ApiResponse<MemberResponse> me() {
        return ApiResponse.ok(memberService.get(SecurityUtils.currentMemberUuid()));
    }
}
