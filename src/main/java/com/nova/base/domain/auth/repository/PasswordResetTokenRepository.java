package com.nova.base.domain.auth.repository;

import com.nova.base.domain.auth.entity.PasswordResetToken;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /** 회원의 재설정 토큰 모두 삭제 (새로 요청하거나 재설정 완료·탈퇴 시) */
    @Modifying
    @Query("delete from PasswordResetToken t where t.memberId = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);

    /** 만료된 토큰 정리 (예약 작업용) */
    @Modifying
    @Query("delete from PasswordResetToken t where t.expiresAt <= :now")
    int deleteAllExpired(@Param("now") LocalDateTime now);
}
