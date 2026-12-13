package com.nova.base.domain.auth.listener;

import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.event.MemberDeletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 회원이 삭제되면 그 회원의 Refresh Token 을 모두 지운다 (모든 기기 로그아웃). */
@Component
@RequiredArgsConstructor
public class MemberDeletedEventListener {

    private final RefreshTokenRepository refreshTokenRepository;

    @EventListener
    public void onMemberDeleted(MemberDeletedEvent event) {
        refreshTokenRepository.deleteAllByMemberId(event.memberId());
    }
}
