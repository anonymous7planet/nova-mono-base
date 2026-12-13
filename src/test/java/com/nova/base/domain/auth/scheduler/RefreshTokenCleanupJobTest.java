package com.nova.base.domain.auth.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.base.domain.auth.entity.RefreshToken;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.type.Gender;
import java.time.Clock;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class RefreshTokenCleanupJobTest {

    @Autowired
    RefreshTokenCleanupJob job;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    Clock clock;

    @Autowired
    ScheduledTaskHolder scheduledTaskHolder;

    @Test
    @DisplayName("만료된 토큰만 지우고, 아직 유효한 토큰은 남긴다")
    void deletesOnlyExpired() {
        Member member = memberRepository.save(Member.builder()
                .email("cleanup@nova.com")
                .password("{noop}x")
                .name("정리")
                .gender(Gender.MALE)
                .build());
        LocalDateTime now = LocalDateTime.now(clock);
        refreshTokenRepository.save(new RefreshToken(member.getId(), "a".repeat(64), now.minusDays(1)));
        refreshTokenRepository.save(new RefreshToken(member.getId(), "b".repeat(64), now.minusSeconds(1)));
        RefreshToken alive =
                refreshTokenRepository.save(new RefreshToken(member.getId(), "c".repeat(64), now.plusDays(1)));

        int deleted = job.cleanup();

        assertThat(deleted).isEqualTo(2);
        assertThat(refreshTokenRepository.findAll())
                .extracting(RefreshToken::getTokenHash)
                .containsExactly(alive.getTokenHash());
    }

    @Test
    @DisplayName("예약 작업으로 등록되어 있다")
    void registeredAsScheduledTask() {
        assertThat(scheduledTaskHolder.getScheduledTasks())
                .anyMatch(task -> task.toString().contains("RefreshTokenCleanupJob.cleanup"));
    }
}
