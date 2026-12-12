package com.nova.base.domain.member.controller;

import com.nova.base.domain.member.dto.MemberCreateRequest;
import com.nova.base.domain.member.dto.MemberResponse;
import com.nova.base.domain.member.dto.MemberSearchRequest;
import com.nova.base.domain.member.dto.MemberUpdateRequest;
import com.nova.base.domain.member.service.MemberService;
import com.nova.base.global.common.response.ApiResponse;
import com.nova.base.global.common.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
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

@Tag(name = "회원", description = "회원 CRUD 예시 API")
@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "회원 등록")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MemberResponse> create(@RequestBody @Valid MemberCreateRequest request) {
        return ApiResponse.ok(memberService.create(request));
    }

    @Operation(summary = "회원 단건 조회")
    @GetMapping("/{id}")
    public ApiResponse<MemberResponse> get(@PathVariable @Positive Long id) {
        return ApiResponse.ok(memberService.get(id));
    }

    @Operation(summary = "회원 목록 조회", description = "page 는 1부터 시작. keyword 로 이름/이메일 검색")
    @GetMapping
    public ApiResponse<PageResponse<MemberResponse>> search(@ParameterObject @Valid MemberSearchRequest request) {
        return ApiResponse.ok(memberService.search(request));
    }

    @Operation(summary = "회원 수정")
    @PutMapping("/{id}")
    public ApiResponse<MemberResponse> update(@PathVariable @Positive Long id,
                                              @RequestBody @Valid MemberUpdateRequest request) {
        return ApiResponse.ok(memberService.update(id, request));
    }

    @Operation(summary = "회원 삭제")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable @Positive Long id) {
        memberService.delete(id);
        return ApiResponse.ok();
    }
}
