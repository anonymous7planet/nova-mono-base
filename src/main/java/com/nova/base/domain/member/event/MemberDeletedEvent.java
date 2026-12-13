package com.nova.base.domain.member.event;

import java.util.UUID;

/**
 * 회원 삭제(탈퇴) 이벤트.
 * <p>
 * 회원 도메인이 다른 도메인(인증 등)을 직접 알지 않도록, 삭제 사실만 알리고
 * 후처리는 각 도메인의 리스너가 맡는다. (같은 트랜잭션에서 동기 실행)
 *
 * @param memberId 내부 PK
 * @param uuid     외부 ID
 */
public record MemberDeletedEvent(Long memberId, UUID uuid) {}
