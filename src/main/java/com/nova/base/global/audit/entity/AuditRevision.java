package com.nova.base.global.audit.entity;

import com.nova.base.global.audit.AuditRevisionListener;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

/**
 * 변경 이력 1건(리비전) = 트랜잭션 1개. "누가, 언제, 어떤 요청에서" 바꿨는지 기록한다.
 * 실제로 바뀐 값은 {테이블}_aud 에 이 리비전 번호(rev)와 함께 저장된다.
 */
@Getter
@Setter
@Entity
@Table(name = "audit_revision")
@RevisionEntity(AuditRevisionListener.class)
public class AuditRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @RevisionNumber
    private Long id;

    @RevisionTimestamp
    @Column(name = "revision_at", nullable = false)
    private LocalDateTime revisionAt;

    /** 바꾼 사람 (로그인 회원 UUID). 회원가입·예약 작업처럼 로그인 없이 바뀌면 null */
    @Column(length = 36)
    private String actor;

    /** 요청 추적 번호 → 로그에서 같은 요청을 찾을 수 있다 */
    @Column(name = "trace_id", length = 64)
    private String traceId;
}
