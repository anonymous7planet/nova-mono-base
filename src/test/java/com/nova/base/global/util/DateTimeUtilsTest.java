package com.nova.base.global.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DateTimeUtilsTest {

    @Test
    @DisplayName("날짜/일시 포맷")
    void format() {
        assertThat(DateTimeUtils.format(LocalDate.of(2026, 1, 5))).isEqualTo("2026-01-05");
        assertThat(DateTimeUtils.format(LocalDateTime.of(2026, 1, 5, 9, 3, 7))).isEqualTo("2026-01-05 09:03:07");
        assertThat(DateTimeUtils.format((LocalDate) null)).isNull();
    }

    @Test
    @DisplayName("문자열 → 날짜/일시")
    void parse() {
        assertThat(DateTimeUtils.parseDate("2026-12-12")).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(DateTimeUtils.parseDateTime("2026-12-12 13:00:00"))
                .isEqualTo(LocalDateTime.of(2026, 12, 12, 13, 0, 0));
    }

    @Test
    @DisplayName("형식이 틀리면 IllegalArgumentException")
    void parseInvalid() {
        assertThatThrownBy(() -> DateTimeUtils.parseDate("2026/12/12"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DateTimeUtils.parseDateTime(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
