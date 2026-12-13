package com.nova.base.domain.member.dto;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "회원 응답 (내부 PK 는 노출하지 않음)")
public record MemberResponse(
        @Schema(description = "회원 외부 ID") UUID uuid,
        String email,
        String name,
        Gender gender,
        MemberStatus status,
        MemberRole role,
        @Schema(description = "로그인 잠금 해제 시각 (null 이면 잠금 이력 없음)") LocalDateTime lockedUntil,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String createdBy,
        String updatedBy
) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getUuid(),
                member.getEmail(),
                member.getName(),
                member.getGender(),
                member.getStatus(),
                member.getRole(),
                member.getLockedUntil(),
                member.getCreatedAt(),
                member.getUpdatedAt(),
                member.getCreatedBy(),
                member.getUpdatedBy()
        );
    }
}
