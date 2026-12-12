package com.nova.base.global.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 날짜·시간 유틸. 한국 시간(Asia/Seoul) 기준.
 */
public final class DateTimeUtils {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");
    public static final String DATE_PATTERN = "yyyy-MM-dd";
    public static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern(DATE_PATTERN);
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);

    private DateTimeUtils() {
    }

    public static LocalDateTime nowKst() {
        return LocalDateTime.now(KST);
    }

    public static LocalDate todayKst() {
        return LocalDate.now(KST);
    }

    /** null 이면 null 반환 */
    public static String format(LocalDate date) {
        return date == null ? null : date.format(DATE_FORMATTER);
    }

    /** null 이면 null 반환 */
    public static String format(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.format(DATE_TIME_FORMATTER);
    }

    /** "yyyy-MM-dd" → LocalDate. 형식이 틀리면 IllegalArgumentException */
    public static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text, DATE_FORMATTER);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("날짜 형식이 올바르지 않습니다(" + DATE_PATTERN + "): " + text, e);
        }
    }

    /** "yyyy-MM-dd HH:mm:ss" → LocalDateTime. 형식이 틀리면 IllegalArgumentException */
    public static LocalDateTime parseDateTime(String text) {
        try {
            return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("일시 형식이 올바르지 않습니다(" + DATE_TIME_PATTERN + "): " + text, e);
        }
    }
}
