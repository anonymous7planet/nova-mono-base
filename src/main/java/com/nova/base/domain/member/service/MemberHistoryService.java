package com.nova.base.domain.member.service;

import com.nova.base.domain.member.dto.MemberHistoryResponse;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.exception.MemberErrorCode;
import com.nova.base.global.audit.entity.AuditRevision;
import com.nova.base.global.exception.NotFoundException;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 변경 이력 조회 (Hibernate Envers). 탈퇴(삭제)한 회원의 이력도 볼 수 있다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberHistoryService {

    /** 한 번에 보여 줄 최대 건수 (최근 것부터) */
    static final int MAX_RESULTS = 100;

    private final EntityManager entityManager;

    @SuppressWarnings("unchecked")
    public List<MemberHistoryResponse> history(UUID uuid) {
        List<Object[]> rows = AuditReaderFactory.get(entityManager)
                .createQuery()
                .forRevisionsOfEntity(Member.class, false, true) // [엔티티, 리비전, 변경 종류], 삭제 이력 포함
                .add(AuditEntity.property("uuid").eq(uuid))
                .addOrder(AuditEntity.revisionNumber().desc())
                .setMaxResults(MAX_RESULTS)
                .getResultList();
        if (rows.isEmpty()) {
            throw new NotFoundException(MemberErrorCode.MEMBER_NOT_FOUND);
        }
        return rows.stream()
                .map(row -> MemberHistoryResponse.of((Member) row[0], (AuditRevision) row[1], (RevisionType) row[2]))
                .toList();
    }
}
