package com.nova.base.domain.member.listener;

import com.nova.base.domain.member.event.MemberDeletedEvent;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 탈퇴(삭제)한 회원의 지난 이력에서도 개인정보(이메일·이름)를 지운다.
 * 누가 언제 상태·권한을 바꿨는지는 그대로 남는다.
 * (탈퇴 시점의 이력은 이미 익명화된 값으로 기록된다)
 */
@Component
@RequiredArgsConstructor
public class MemberHistoryAnonymizer {

    private final EntityManager entityManager;

    @EventListener
    public void onMemberDeleted(MemberDeletedEvent event) {
        entityManager
                .createNativeQuery("update member_aud set email = :email, name = :name where id = :id")
                .setParameter("email", "deleted-" + event.uuid() + "@withdrawn.invalid")
                .setParameter("name", "탈퇴회원")
                .setParameter("id", event.memberId())
                .executeUpdate();
    }
}
