package com.nova.base.global.sql;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.gavlyukovskiy.boot.jdbc.decorator.DecoratedDataSource;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** P6Spy 는 local 에서만 켜지고, 끄면 원래 DataSource 를 그대로 쓴다 */
class P6SpyDataSourceTest {

    @Nested
    @SpringBootTest
    @DisplayName("local 프로필 (기본)")
    class Enabled {

        @Autowired
        DataSource dataSource;

        @Test
        @DisplayName("DataSource 가 P6Spy 로 감싸진다")
        void decorated() {
            assertThat(dataSource).isInstanceOf(DecoratedDataSource.class);
        }
    }

    @Nested
    @SpringBootTest(properties = "decorator.datasource.enabled=false")
    @DisplayName("끈 경우 (prod 와 같은 설정)")
    class Disabled {

        @Autowired
        DataSource dataSource;

        @Test
        @DisplayName("DataSource 를 감싸지 않는다")
        void notDecorated() {
            assertThat(dataSource).isNotInstanceOf(DecoratedDataSource.class);
        }
    }
}
