package com.nova.base.global.sql;

import com.p6spy.engine.spy.appender.MessageFormattingStrategy;
import java.util.Locale;
import org.hibernate.engine.jdbc.internal.FormatStyle;
import org.springframework.util.StringUtils;

/**
 * P6Spy SQL 로그 형식.
 * <p>
 * 실행된 SQL 을 <b>파라미터 값이 채워진 상태</b>로 보기 좋게 줄바꿈해서 찍는다.
 * <pre>
 * [SQL] 3ms | statement
 *     select ... from member m1_0 where m1_0.email='hong@nova.com'
 * </pre>
 * 개발용이다. 운영에서는 개인정보·비밀번호 해시가 로그에 남을 수 있으므로 켜지 않는다.
 */
public class P6SpySqlFormatter implements MessageFormattingStrategy {

    @Override
    public String formatMessage(
            int connectionId, String now, long elapsed, String category, String prepared, String sql, String url) {
        if (!StringUtils.hasText(sql)) {
            return "[SQL] " + elapsed + "ms | " + category; // commit, rollback 등
        }
        return "[SQL] " + elapsed + "ms | " + category + format(sql);
    }

    static String format(String sql) {
        String trimmed = sql.trim().toLowerCase(Locale.ROOT);
        if (trimmed.startsWith("create") || trimmed.startsWith("alter") || trimmed.startsWith("comment")) {
            return FormatStyle.DDL.getFormatter().format(sql);
        }
        return FormatStyle.BASIC.getFormatter().format(sql);
    }
}
