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
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.type.SqlTypes;

/**
 * 회원.
 * <ul>
 *     <li>id   : 내부 PK (자동 증가). 조인·외래키 전용, API 로 노출하지 않음</li>
 *     <li>uuid : 외부 ID. API 경로·응답·JWT sub 에 사용</li>
 * </ul>
 * <b>Soft Delete</b>: {@code delete} 하면 실제로 지우지 않고 deleted_at 에 시각만 기록한다.
 * 삭제된 회원은 JPA 조회(findBy..., JPQL)에서 자동으로 빠진다. (네이티브 SQL 은 직접 조건을 넣어야 함)
 */
@Getter
@Entity
@Table(name = "member")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
@Audited // 변경 이력 기록 (member_aud). 비밀번호·로그인 실패 기록은 제외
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
    @NotAudited // 비밀번호(해시)는 이력에 남기지 않는다. 변경 사실은 tokenVersion 증가로 보임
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

    /** 연속 로그인 실패 횟수 (성공·잠금 시 0 으로 초기화) */
    @NotAudited // 로그인 실패마다 이력이 쌓이지 않도록 제외
    @Column(name = "login_fail_count", nullable = false)
    private int loginFailCount;

    /** Access Token 버전. 올리면 그 전에 발급된 토큰이 모두 무효가 된다 */
    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    /** 이 시각까지 로그인 잠금. null 이면 잠기지 않음 */
    @NotAudited
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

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
        // 권한·상태가 바뀌면 기존 토큰(예전 권한이 들어 있음)을 바로 무효화
        if (this.status != status || this.role != role) {
            revokeTokens();
        }
        this.name = name;
        this.gender = gender;
        this.status = status;
        this.role = role;
    }

    /**
     * 탈퇴 전 개인정보 비식별화.
     * <ul>
     *     <li>이메일을 바꿔 같은 이메일로 다시 가입할 수 있게 한다 (이메일 유니크 제약 회피)</li>
     *     <li>이름·비밀번호를 지워 개인정보를 남기지 않는다</li>
     * </ul>
     */
    public void anonymize() {
        this.email = "deleted-" + uuid + "@withdrawn.invalid";
        this.name = "탈퇴회원";
        this.password = "";
        this.status = MemberStatus.INACTIVE;
        resetLoginFailure();
        revokeTokens();
    }

    /** 비밀번호 변경 (암호화된 값만 받는다). 기존 Access Token 도 무효화 */
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
        revokeTokens();
    }

    /** 지금까지 발급된 Access Token 을 모두 무효화 */
    public void revokeTokens() {
        tokenVersion++;
    }

    /** now 기준으로 로그인이 잠겨 있는지 */
    public boolean isLoginLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /**
     * 로그인 실패 1회 기록. 연속 실패가 maxAttempts 에 도달하면 lockUntil 까지 잠근다.
     *
     * @return 이번 실패로 잠겼으면 true
     */
    public boolean recordLoginFailure(int maxAttempts, LocalDateTime lockUntil) {
        loginFailCount++;
        if (loginFailCount >= maxAttempts) {
            loginFailCount = 0;
            lockedUntil = lockUntil;
            return true;
        }
        return false;
    }

    /** 로그인 성공 또는 관리자 잠금 해제: 실패 횟수·잠금 초기화 */
    public void resetLoginFailure() {
        loginFailCount = 0;
        lockedUntil = null;
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }
}
