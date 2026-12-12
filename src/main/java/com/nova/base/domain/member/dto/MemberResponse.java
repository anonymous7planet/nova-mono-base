package com.nova.base.domain.member.dto;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "회원 응답")
public record MemberResponse(
        Long id,
        String email,
        String name,
        Gender gender,
        MemberStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getEmail(),
                member.getName(),
                member.getGender(),
                member.getStatus(),
                member.getCreatedAt(),
                member.getUpdatedAt()
        );
    }
}
