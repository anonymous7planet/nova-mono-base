package com.nova.base.domain.member.repository;

import com.nova.base.domain.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByEmail(String email);

    /** 이름 또는 이메일에 키워드가 포함된 회원 */
    Page<Member> findByNameContainingOrEmailContaining(String name, String email, Pageable pageable);
}
