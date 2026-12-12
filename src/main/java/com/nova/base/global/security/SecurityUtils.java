package com.nova.base.global.security;

import com.nova.base.global.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * 현재 로그인한 사용자 정보 조회.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** 현재 로그인한 회원의 외부 ID (토큰의 sub). 로그인 안 했으면 UnauthorizedException */
    public static UUID currentMemberUuid() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return UUID.fromString(jwt.getSubject());
        }
        throw new UnauthorizedException();
    }
}
