package com.nova.base.domain.auth.controller;

import com.nova.base.domain.auth.dto.LoginRequest;
import com.nova.base.domain.auth.dto.PasswordChangeRequest;
import com.nova.base.domain.auth.dto.PasswordResetConfirmRequest;
import com.nova.base.domain.auth.dto.PasswordResetRequest;
import com.nova.base.domain.auth.dto.RefreshTokenRequest;
import com.nova.base.domain.auth.dto.TokenResponse;
import com.nova.base.domain.auth.dto.WithdrawRequest;
import com.nova.base.domain.auth.service.AuthService;
import com.nova.base.domain.auth.service.PasswordResetService;
import com.nova.base.domain.member.dto.MemberResponse;
import com.nova.base.domain.member.service.MemberService;
import com.nova.base.global.common.response.ApiResponse;
import com.nova.base.global.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "로그인 · 토큰 재발급 · 로그아웃 · 내 계정(비밀번호 변경, 탈퇴)")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;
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

    @Operation(summary = "비밀번호 변경", description = "성공하면 모든 기기의 Refresh Token 이 폐기되어 다시 로그인해야 한다")
    @PatchMapping("/me/password")
    public ApiResponse<Void> changePassword(@RequestBody @Valid PasswordChangeRequest request) {
        authService.changePassword(SecurityUtils.currentMemberUuid(), request);
        return ApiResponse.ok();
    }

    @Operation(summary = "회원 탈퇴", description = "비밀번호로 본인 확인 후 탈퇴")
    @DeleteMapping("/me")
    public ApiResponse<Void> withdraw(@RequestBody @Valid WithdrawRequest request) {
        authService.withdraw(SecurityUtils.currentMemberUuid(), request);
        return ApiResponse.ok();
    }

    @Operation(summary = "비밀번호 재설정 메일 요청", description = "가입된 이메일이면 재설정 링크를 보낸다. 가입 여부와 상관없이 항상 성공 응답")
    @SecurityRequirements
    @PostMapping("/password-reset/request")
    public ApiResponse<Void> requestPasswordReset(@RequestBody @Valid PasswordResetRequest request) {
        passwordResetService.request(request.email());
        return ApiResponse.ok();
    }

    @Operation(summary = "비밀번호 재설정", description = "메일 링크의 토큰으로 새 비밀번호 설정. 성공하면 모든 기기에서 로그아웃되고 로그인 잠금도 풀린다")
    @SecurityRequirements
    @PostMapping("/password-reset/confirm")
    public ApiResponse<Void> confirmPasswordReset(@RequestBody @Valid PasswordResetConfirmRequest request) {
        passwordResetService.confirm(request);
        return ApiResponse.ok();
    }
}
