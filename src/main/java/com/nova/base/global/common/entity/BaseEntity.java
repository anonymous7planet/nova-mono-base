package com.nova.base.global.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.LastModifiedBy;

/**
 * 생성·수정일시 + 등록자·수정자를 자동으로 채워 주는 공통 엔티티.
 * <p>
 * 등록자·수정자에는 로그인한 회원의 외부 ID(UUID) 가 들어간다. (AuditorAware 참고)
 * 로그인하지 않은 요청(회원가입 등)이나 시스템 작업은 null.
 * <ul>
 *     <li>사람이 만들고 고치는 데이터 → BaseEntity</li>
 *     <li>시스템이 만드는 데이터(토큰, 로그 등) → BaseTimeEntity</li>
 * </ul>
 */
@Getter
@MappedSuperclass
public abstract class BaseEntity extends BaseTimeEntity {

    @CreatedBy
    @Column(name = "created_by", length = 36, updatable = false)
    private String createdBy;

    @LastModifiedBy
    @Column(name = "updated_by", length = 36)
    private String updatedBy;
}
