package com.nova.base.domain.auth.repository;

import com.nova.base.domain.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** 회원의 만료된 토큰 정리 */
    @Modifying
    @Query("delete from RefreshToken r where r.memberId = :memberId and r.expiresAt <= :now")
    int deleteExpiredByMemberId(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);
}
