package com.nova.base.domain.auth.scheduler;

import com.nova.base.domain.auth.repository.PasswordResetTokenRepository;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 만료된 Refresh Token · 비밀번호 재설정 토큰 정리 (기본: 매일 새벽 4시).
 * <p>
 * 로그인할 때도 본인의 만료 토큰을 지우지만, 다시 로그인하지 않는 회원의 토큰은 계속 쌓이므로 주기적으로 지운다.
 * 여러 서버에서 동시에 실행돼도 결과가 같다 (이미 지운 행은 다시 지워지지 않음).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RefreshTokenCleanupJob {

    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final Clock clock;

    @Scheduled(cron = "${app.auth.refresh-token-cleanup-cron:0 0 4 * * *}", zone = "Asia/Seoul")
    @Transactional
    public int cleanup() {
        LocalDateTime now = LocalDateTime.now(clock);
        int deleted = refreshTokenRepository.deleteAllExpired(now);
        int resetDeleted = passwordResetTokenRepository.deleteAllExpired(now);
        log.info("만료된 Refresh Token {}건, 비밀번호 재설정 토큰 {}건 삭제", deleted, resetDeleted);
        return deleted;
    }
}
