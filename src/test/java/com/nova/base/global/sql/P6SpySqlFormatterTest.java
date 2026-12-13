package com.nova.base.global.sql;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class P6SpySqlFormatterTest {

    private final P6SpySqlFormatter formatter = new P6SpySqlFormatter();

    @Test
    @DisplayName("값이 채워진 SQL 을 실행 시간과 함께 여러 줄로 정리한다")
    void formatsSqlWithElapsed() {
        String message = formatter.formatMessage(
                1,
                "",
                3,
                "statement",
                "select * from member where email=?",
                "select id, email from member where email='hong@nova.com'",
                "jdbc:h2:mem:nova");

        assertThat(message).startsWith("[SQL] 3ms | statement");
        assertThat(message).contains("email='hong@nova.com'");
        assertThat(message.lines().count()).isGreaterThan(1);
    }

    @Test
    @DisplayName("SQL 이 없는 이벤트(commit 등)는 한 줄로")
    void noSql() {
        assertThat(formatter.formatMessage(1, "", 0, "commit", "", "", "url")).isEqualTo("[SQL] 0ms | commit");
    }

    @Test
    @DisplayName("DDL 은 DDL 형식으로 정리")
    void ddl() {
        assertThat(P6SpySqlFormatter.format("create table t (id bigint, name varchar(10))"))
                .contains("create table t");
    }
}
