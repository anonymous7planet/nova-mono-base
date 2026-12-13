package com.nova.base.global.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.base.global.audit.entity.AuditRevision;
import com.nova.base.global.filter.TraceIdFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class AuditRevisionListenerTest {

    private final AuditRevisionListener listener = new AuditRevisionListener();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    @DisplayName("로그인 회원(JWT sub)과 traceId 를 리비전에 채운다")
    void loggedIn() {
        Jwt jwt = Jwt.withTokenValue("t")
                .header("alg", "none")
                .subject("member-uuid")
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        MDC.put(TraceIdFilter.TRACE_ID, "trace-1");

        AuditRevision revision = new AuditRevision();
        listener.newRevision(revision);

        assertThat(revision.getActor()).isEqualTo("member-uuid");
        assertThat(revision.getTraceId()).isEqualTo("trace-1");
    }

    @Test
    @DisplayName("로그인 없이(회원가입·예약 작업) 바뀌면 바꾼 사람은 null")
    void anonymous() {
        AuditRevision revision = new AuditRevision();
        listener.newRevision(revision);
        assertThat(revision.getActor()).isNull();
        assertThat(revision.getTraceId()).isNull();

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("someone", "pw"));
        listener.newRevision(revision);
        assertThat(revision.getActor()).as("JWT 가 아닌 인증은 기록하지 않음").isNull();
    }
}
