package com.nova.base.global.exception;

import com.nova.base.global.common.response.ApiResponse;
import com.nova.base.global.common.response.ErrorResponse;
import com.nova.base.global.common.response.ErrorResponse.FieldErrorDetail;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 전역 예외 처리기. 컨트롤러에서 발생한 예외를 공통 응답(ApiResponse) 으로 바꾼다.
 * <ul>
 *     <li>4xx: 클라이언트 잘못 → WARN 로그</li>
 *     <li>5xx: 서버 잘못 → ERROR 로그 (스택트레이스 포함)</li>
 * </ul>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 사용자정의 예외 (BusinessException 과 하위 예외 전부) */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
        ErrorCode errorCode = e.getErrorCode();
        if (errorCode.getStatus().is5xxServerError()) {
            log.error("[BusinessException] {} - {}", errorCode.getCode(), e.getMessage(), e);
        } else {
            log.warn("[BusinessException] {} - {}", errorCode.getCode(), e.getMessage());
        }
        return toResponse(errorCode, ErrorResponse.of(errorCode, e.getMessage()));
    }

    /** @Valid 검증 실패 (@RequestBody, @ModelAttribute) */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiResponse<Void>> handleBind(BindException e) {
        List<FieldErrorDetail> fieldErrors = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldErrorDetail(fe.getField(), fe.getRejectedValue(), fe.getDefaultMessage()))
                .toList();
        log.warn("[ValidationException] {}", fieldErrors);
        return toResponse(CommonErrorCode.INVALID_INPUT, ErrorResponse.of(CommonErrorCode.INVALID_INPUT, fieldErrors));
    }

    /** 컨트롤러 메서드 파라미터 검증 실패 (@PathVariable, @RequestParam 에 붙은 제약) */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodValidation(HandlerMethodValidationException e) {
        List<FieldErrorDetail> fieldErrors = e.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new FieldErrorDetail(
                                result.getMethodParameter().getParameterName(),
                                result.getArgument(),
                                error.getDefaultMessage())))
                .toList();
        log.warn("[MethodValidationException] {}", fieldErrors);
        return toResponse(CommonErrorCode.INVALID_INPUT, ErrorResponse.of(CommonErrorCode.INVALID_INPUT, fieldErrors));
    }

    /** 서비스 계층 등에서 @Validated 검증 실패 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException e) {
        List<FieldErrorDetail> fieldErrors = e.getConstraintViolations().stream()
                .map(v -> new FieldErrorDetail(v.getPropertyPath().toString(), v.getInvalidValue(), v.getMessage()))
                .toList();
        log.warn("[ConstraintViolationException] {}", fieldErrors);
        return toResponse(CommonErrorCode.INVALID_INPUT, ErrorResponse.of(CommonErrorCode.INVALID_INPUT, fieldErrors));
    }

    /** 파라미터 타입 불일치 (예: id 자리에 문자) */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("[TypeMismatch] {}={}", e.getName(), e.getValue());
        String message = "'%s' 값의 형식이 올바르지 않습니다.".formatted(e.getName());
        return toResponse(CommonErrorCode.INVALID_TYPE, ErrorResponse.of(CommonErrorCode.INVALID_TYPE, message));
    }

    /** 필수 쿼리 파라미터 누락 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException e) {
        log.warn("[MissingParameter] {}", e.getParameterName());
        String message = "필수 파라미터 '%s' 가 없습니다.".formatted(e.getParameterName());
        return toResponse(
                CommonErrorCode.MISSING_PARAMETER, ErrorResponse.of(CommonErrorCode.MISSING_PARAMETER, message));
    }

    /** JSON 문법 오류, enum 에 없는 값 등 */
    /** multipart 파트 누락 (예: 파일 업로드에서 file 필드 없음) */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingPart(MissingServletRequestPartException e) {
        log.warn("[MissingPart] {}", e.getRequestPartName());
        String message = "필수 파트 '%s' 가 없습니다.".formatted(e.getRequestPartName());
        return toResponse(
                CommonErrorCode.MISSING_PARAMETER, ErrorResponse.of(CommonErrorCode.MISSING_PARAMETER, message));
    }

    /** 업로드 크기 초과 (spring.servlet.multipart.max-file-size / max-request-size) */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        log.warn("[MaxUploadSize] {}", e.getMessage());
        return toResponse(CommonErrorCode.PAYLOAD_TOO_LARGE, ErrorResponse.of(CommonErrorCode.PAYLOAD_TOO_LARGE));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("[NotReadable] {}", e.getMessage());
        return toResponse(CommonErrorCode.UNREADABLE_BODY, ErrorResponse.of(CommonErrorCode.UNREADABLE_BODY));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("[MethodNotSupported] {}", e.getMethod());
        return toResponse(CommonErrorCode.METHOD_NOT_ALLOWED, ErrorResponse.of(CommonErrorCode.METHOD_NOT_ALLOWED));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaType(HttpMediaTypeNotSupportedException e) {
        log.warn("[MediaTypeNotSupported] {}", e.getContentType());
        return toResponse(
                CommonErrorCode.UNSUPPORTED_MEDIA_TYPE, ErrorResponse.of(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE));
    }

    /** 없는 URL */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException e) {
        log.warn("[NoResource] {}", e.getResourcePath());
        return toResponse(CommonErrorCode.RESOURCE_NOT_FOUND, ErrorResponse.of(CommonErrorCode.RESOURCE_NOT_FOUND));
    }

    /** 메서드 보안(@PreAuthorize 등) 권한 부족 */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException e) {
        log.warn("[AccessDenied] {}", e.getMessage());
        return toResponse(CommonErrorCode.FORBIDDEN, ErrorResponse.of(CommonErrorCode.FORBIDDEN));
    }

    /** 그 외 예상하지 못한 모든 예외 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception e) {
        log.error("[UnhandledException] {}", e.getMessage(), e);
        return toResponse(
                CommonErrorCode.INTERNAL_SERVER_ERROR, ErrorResponse.of(CommonErrorCode.INTERNAL_SERVER_ERROR));
    }

    private ResponseEntity<ApiResponse<Void>> toResponse(ErrorCode errorCode, ErrorResponse body) {
        return ResponseEntity.status(errorCode.getStatus()).body(ApiResponse.fail(body));
    }
}
