package com.nova.base.domain.auth.repository;

import com.nova.base.domain.auth.entity.RefreshToken;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** 회원의 만료된 토큰 정리 */
    @Modifying
    @Query("delete from RefreshToken r where r.memberId = :memberId and r.expiresAt <= :now")
    int deleteExpiredByMemberId(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

    /** 회원의 모든 Refresh Token 삭제 (비밀번호 변경·탈퇴 시 모든 기기 로그아웃) */
    @Modifying
    @Query("delete from RefreshToken r where r.memberId = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);

    /** 전체 회원의 만료된 토큰 정리 (예약 작업용) */
    @Modifying
    @Query("delete from RefreshToken r where r.expiresAt <= :now")
    int deleteAllExpired(@Param("now") LocalDateTime now);
}
