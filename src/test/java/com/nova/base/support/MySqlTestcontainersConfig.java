package com.nova.base.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;

/**
 * 테스트용 MySQL 컨테이너 설정.
 * <p>
 * {@code @ServiceConnection} 이 컨테이너 접속 정보(URL·계정)를 DataSource 에 자동으로 연결한다.
 * 사용: {@code @Import(MySqlTestcontainersConfig.class)}
 */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlTestcontainersConfig {

    /** 운영과 같은 버전 (compose.yml 과 맞춤) */
    public static final String MYSQL_IMAGE = "mysql:8.4";

    @Bean
    @ServiceConnection
    MySQLContainer mySqlContainer() {
        return new MySQLContainer(MYSQL_IMAGE);
    }
}
