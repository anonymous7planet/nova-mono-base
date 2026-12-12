package com.nova.base;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 애플리케이션 시작점.
 * <p>
 * UserDetailsServiceAutoConfiguration 제외: 인증 방식(JWT 등)을 붙이기 전까지
 * 스프링이 임시 계정/비밀번호를 자동 생성하지 않도록 한다.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class NovaBaseApplication {

    public static void main(String[] args) {
        SpringApplication.run(NovaBaseApplication.class, args);
    }
}
