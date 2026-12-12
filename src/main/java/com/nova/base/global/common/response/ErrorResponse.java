package com.nova.base.global.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nova.base.global.exception.ErrorCode;
import com.nova.base.global.filter.TraceIdFilter;
import org.slf4j.MDC;

import java.util.List;

/**
 * 실패 응답의 error 부분.
 *
 * @param code        에러 코드 (예: C001, M001)
 * @param message     사용자에게 보여줄 메시지
 * @param traceId     요청 추적 번호 (로그 검색용)
 * @param fieldErrors 입력값 검증 실패 목록 (없으면 생략)
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(String code, String message, String traceId, List<FieldErrorDetail> fieldErrors) {

    public static ErrorResponse of(ErrorCode errorCode) {
        return of(errorCode, errorCode.getMessage());
    }

    public static ErrorResponse of(ErrorCode errorCode, String message) {
        return new ErrorResponse(errorCode.getCode(), message, currentTraceId(), List.of());
    }

    public static ErrorResponse of(ErrorCode errorCode, List<FieldErrorDetail> fieldErrors) {
        return new ErrorResponse(errorCode.getCode(), errorCode.getMessage(), currentTraceId(), fieldErrors);
    }

    private static String currentTraceId() {
        return MDC.get(TraceIdFilter.TRACE_ID);
    }

    /**
     * @param field         잘못된 필드 이름
     * @param rejectedValue 사용자가 보낸 값
     * @param reason        실패 이유
     */
    public record FieldErrorDetail(String field, Object rejectedValue, String reason) {
    }
}
