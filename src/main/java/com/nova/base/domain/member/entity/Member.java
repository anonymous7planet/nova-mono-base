package com.nova.base.domain.member.entity;

import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/**
 * 회원.
 * <ul>
 *     <li>id   : 내부 PK (자동 증가). 조인·외래키 전용, API 로 노출하지 않음</li>
 *     <li>uuid : 외부 ID. API 경로·응답·JWT sub 에 사용</li>
 * </ul>
 */
@Getter
@Entity
@Table(name = "member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 36, unique = true, updatable = false)
    private UUID uuid;

    @Column(nullable = false, length = 100, unique = true)
    private String email;

    /** 암호화된 비밀번호 (원문 저장 금지) */
    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 50)
    private String name;

    @Convert(converter = Gender.JpaConverter.class)
    @Column(nullable = false, length = 10)
    private Gender gender;

    @Convert(converter = MemberStatus.JpaConverter.class)
    @Column(nullable = false, length = 20)
    private MemberStatus status;

    @Convert(converter = MemberRole.JpaConverter.class)
    @Column(nullable = false, length = 20)
    private MemberRole role;

    /** role 을 생략하면 USER */
    @Builder
    private Member(String email, String password, String name, Gender gender, MemberRole role) {
        this.uuid = UUID.randomUUID();
        this.email = email;
        this.password = password;
        this.name = name;
        this.gender = gender;
        this.status = MemberStatus.ACTIVE;
        this.role = role == null ? MemberRole.USER : role;
    }

    public void update(String name, Gender gender, MemberStatus status, MemberRole role) {
        this.name = name;
        this.gender = gender;
        this.status = status;
        this.role = role;
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }
}
