package com.nova.base.domain.member.init;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.global.util.MaskingUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 애플리케이션 시작 시 관리자 계정이 없으면 만든다.
 * ADMIN_EMAIL, ADMIN_PASSWORD 환경변수가 없으면 아무것도 하지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAccountInitializer implements ApplicationRunner {

    private final InitAdminProperties properties;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured() || memberRepository.existsByEmail(properties.email())) {
            return;
        }
        memberRepository.save(Member.builder()
                .email(properties.email())
                .password(passwordEncoder.encode(properties.password()))
                .name("관리자")
                .gender(Gender.MALE)
                .role(MemberRole.ADMIN)
                .build());
        log.info("관리자 계정 생성: {}", MaskingUtils.maskEmail(properties.email()));
    }
}
