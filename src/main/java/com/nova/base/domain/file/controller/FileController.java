package com.nova.base.domain.file.controller;

import com.nova.base.domain.file.dto.FileDownload;
import com.nova.base.domain.file.dto.FileResponse;
import com.nova.base.domain.file.service.FileService;
import com.nova.base.global.common.response.ApiResponse;
import com.nova.base.global.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "파일", description = "파일 업로드 · 내려받기 · 삭제 (로그인 필요)")
@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @Operation(summary = "파일 업로드", description = "multipart/form-data 의 file 필드로 전송. 크기·확장자 제한은 설정 참고")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FileResponse> upload(@RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(fileService.upload(file));
    }

    @Operation(summary = "파일 정보 조회")
    @GetMapping("/{uuid}/info")
    public ApiResponse<FileResponse> info(@PathVariable UUID uuid) {
        return ApiResponse.ok(fileService.get(uuid));
    }

    @Operation(summary = "파일 내려받기", description = "브라우저에서 바로 열리지 않고 항상 다운로드된다 (보안)")
    @GetMapping("/{uuid}")
    public ResponseEntity<Resource> download(@PathVariable UUID uuid) {
        FileDownload file = fileService.download(uuid);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.originalName(), StandardCharsets.UTF_8) // 한글 파일명
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.size())
                .body(file.resource());
    }

    @Operation(summary = "파일 삭제", description = "올린 본인 또는 ADMIN 만 가능")
    @DeleteMapping("/{uuid}")
    public ApiResponse<Void> delete(@PathVariable UUID uuid) {
        fileService.delete(uuid, SecurityUtils.currentMemberUuid(), SecurityUtils.hasRole("ADMIN"));
        return ApiResponse.ok();
    }
}
