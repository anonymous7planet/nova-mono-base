package com.nova.base.global.common.code;

import com.nova.base.global.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "공통코드", description = "공통코드(enum) 조회 API")
@RestController
@RequestMapping("/api/v1/common-codes")
@RequiredArgsConstructor
public class CommonCodeController {

    private final CommonCodeRegistry commonCodeRegistry;

    @Operation(summary = "전체 공통코드 조회")
    @GetMapping
    public ApiResponse<Map<String, List<CodeResponse>>> findAll() {
        return ApiResponse.ok(commonCodeRegistry.findAll());
    }

    @Operation(summary = "공통코드 그룹 조회", description = "그룹 이름은 enum 클래스 이름 (예: Gender)")
    @GetMapping("/{name}")
    public ApiResponse<List<CodeResponse>> findByName(@PathVariable String name) {
        return ApiResponse.ok(commonCodeRegistry.findByName(name));
    }
}
