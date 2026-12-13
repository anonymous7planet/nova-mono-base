package com.nova.base.domain.file.dto;

import com.nova.base.domain.file.entity.UploadFile;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "업로드 파일 정보 (저장 경로는 노출하지 않음)")
public record FileResponse(
        @Schema(description = "파일 ID") UUID uuid,
        @Schema(description = "원래 파일 이름") String originalName,
        String contentType,
        @Schema(description = "크기 (byte)") long size,
        @Schema(description = "내려받기 주소") String downloadUrl,
        LocalDateTime createdAt,
        @Schema(description = "올린 회원 UUID") String createdBy) {

    public static FileResponse from(UploadFile file) {
        return new FileResponse(
                file.getUuid(),
                file.getOriginalName(),
                file.getContentType(),
                file.getSize(),
                "/api/v1/files/" + file.getUuid(),
                file.getCreatedAt(),
                file.getCreatedBy());
    }
}
