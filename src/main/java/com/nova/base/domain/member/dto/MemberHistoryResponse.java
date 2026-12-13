package com.nova.base.domain.member.dto;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.audit.entity.AuditRevision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import org.hibernate.envers.RevisionType;

@Schema(description = "회원 변경 이력 1건 (그 시점의 값)")
public record MemberHistoryResponse(
        @Schema(description = "이력 번호 (클수록 최근)") Long revision,

        @Schema(description = "변경 종류: CREATE 생성 / UPDATE 수정 / DELETE 삭제")
        String type,

        @Schema(description = "바뀐 시각") LocalDateTime changedAt,

        @Schema(description = "바꾼 사람 (회원 UUID, 로그인 없이 바뀌면 null)")
        String changedBy,

        @Schema(description = "요청 추적 번호 (로그 검색용)") String traceId,
        String email,
        String name,
        Gender gender,
        MemberStatus status,
        MemberRole role,

        @Schema(description = "토큰 버전 (비밀번호 변경·권한 변경 등으로 올라감)")
        int tokenVersion) {

    public static MemberHistoryResponse of(Member member, AuditRevision revision, RevisionType type) {
        return new MemberHistoryResponse(
                revision.getId(),
                switch (type) {
                    case ADD -> "CREATE";
                    case MOD -> "UPDATE";
                    case DEL -> "DELETE";
                },
                revision.getRevisionAt(),
                revision.getActor(),
                revision.getTraceId(),
                member.getEmail(),
                member.getName(),
                member.getGender(),
                member.getStatus(),
                member.getRole(),
                member.getTokenVersion());
    }
}
