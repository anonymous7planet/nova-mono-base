package com.nova.base.global.audit;

import com.nova.base.global.audit.entity.AuditRevision;
import com.nova.base.global.filter.TraceIdFilter;
import org.hibernate.envers.RevisionListener;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** 새 리비전에 바꾼 사람(로그인 회원)과 traceId 를 채운다. */
public class AuditRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        AuditRevision revision = (AuditRevision) revisionEntity;
        revision.setActor(currentActor());
        revision.setTraceId(MDC.get(TraceIdFilter.TRACE_ID));
    }

    private static String currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        }
        return null;
    }
}
