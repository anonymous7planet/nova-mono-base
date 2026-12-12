package com.nova.base.domain.member.entity;

import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.common.entity.BaseTimeEntity;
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

@Getter
@Entity
@Table(name = "member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100, unique = true)
    private String email;

    @Column(nullable = false, length = 50)
    private String name;

    @Convert(converter = Gender.JpaConverter.class)
    @Column(nullable = false, length = 10)
    private Gender gender;

    @Convert(converter = MemberStatus.JpaConverter.class)
    @Column(nullable = false, length = 20)
    private MemberStatus status;

    @Builder
    private Member(String email, String name, Gender gender) {
        this.email = email;
        this.name = name;
        this.gender = gender;
        this.status = MemberStatus.ACTIVE;
    }

    public void update(String name, Gender gender, MemberStatus status) {
        this.name = name;
        this.gender = gender;
        this.status = status;
    }
}
