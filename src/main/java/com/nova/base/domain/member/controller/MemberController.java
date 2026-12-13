package com.nova.base.domain.member.controller;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberHistoryResponse;
import com.nova.base.domain.member.dto.MemberResponse;
import com.nova.base.domain.member.dto.MemberSearchRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.service.MemberHistoryService;
import com.nova.base.domain.member.service.MemberService;
import com.nova.base.global.common.response.ApiResponse;
import com.nova.base.global.common.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원", description = "회원 CRUD 예시 API (회원가입은 누구나, 나머지는 ADMIN)")
@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;
    private final MemberHistoryService memberHistoryService;

    @Operation(summary = "회원 등록 (회원가입)", description = "인증 없이 호출 가능. 권한은 USER 로 생성")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MemberResponse> create(@RequestBody @Valid MemberCreateRequest request) {
        return ApiResponse.ok(memberService.create(request));
    }

    @Operation(summary = "회원 단건 조회")
    @GetMapping("/{uuid}")
    public ApiResponse<MemberResponse> get(@PathVariable UUID uuid) {
        return ApiResponse.ok(memberService.get(uuid));
    }

    @Operation(summary = "회원 목록 조회", description = "page 는 1부터 시작. keyword 로 이름/이메일 검색")
    @GetMapping
    public ApiResponse<PageResponse<MemberResponse>> search(@ParameterObject @Valid MemberSearchRequest request) {
        return ApiResponse.ok(memberService.search(request));
    }

    @Operation(summary = "회원 수정")
    @PutMapping("/{uuid}")
    public ApiResponse<MemberResponse> update(
            @PathVariable UUID uuid, @RequestBody @Valid MemberUpdateRequest request) {
        return ApiResponse.ok(memberService.update(uuid, request));
    }

    @Operation(summary = "회원 변경 이력 (ADMIN)", description = "누가 언제 무엇을 바꿨는지 최근 100건. 탈퇴한 회원도 조회 가능 (개인정보는 익명화)")
    @GetMapping("/{uuid}/history")
    public ApiResponse<List<MemberHistoryResponse>> history(@PathVariable UUID uuid) {
        return ApiResponse.ok(memberHistoryService.history(uuid));
    }

    @Operation(summary = "로그인 잠금 해제", description = "로그인 실패로 잠긴 회원을 바로 풀어 준다")
    @PostMapping("/{uuid}/unlock")
    public ApiResponse<MemberResponse> unlock(@PathVariable UUID uuid) {
        return ApiResponse.ok(memberService.unlockLogin(uuid));
    }

    @Operation(summary = "회원 삭제")
    @DeleteMapping("/{uuid}")
    public ApiResponse<Void> delete(@PathVariable UUID uuid) {
        memberService.delete(uuid);
        return ApiResponse.ok();
    }
}
