package com.nova.base.global.common.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.util.StringUtils;

/**
 * 공통 페이징 요청. 쿼리 파라미터로 받는다. (예: ?page=1&amp;size=20&amp;sort=createdAt,desc)
 * <p>
 * 목록 검색 조건이 필요한 요청 DTO 는 이 클래스를 상속해서 필드만 추가한다.
 */
@Getter
@Setter
public class PageRequestDto {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    @Schema(description = "페이지 번호 (1부터 시작)", example = "1", defaultValue = "1")
    @Min(value = 1, message = "page 는 1 이상이어야 합니다.")
    private Integer page = DEFAULT_PAGE;

    @Schema(description = "페이지 크기 (최대 100)", example = "20", defaultValue = "20")
    @Min(value = 1, message = "size 는 1 이상이어야 합니다.")
    @Max(value = MAX_SIZE, message = "size 는 100 이하여야 합니다.")
    private Integer size = DEFAULT_SIZE;

    @Schema(description = "정렬 (필드,방향)", example = "createdAt,desc")
    @Pattern(regexp = "^$|^[A-Za-z][A-Za-z0-9]*(,(?i)(asc|desc))?$",
            message = "sort 는 '필드' 또는 '필드,asc|desc' 형식이어야 합니다.")
    private String sort;

    /** 정렬 값이 없을 때 쓸 기본 정렬 */
    public Pageable toPageable(Sort defaultSort) {
        return PageRequest.of(safePage() - 1, safeSize(), parseSort(defaultSort));
    }

    public Pageable toPageable() {
        return toPageable(Sort.unsorted());
    }

    private int safePage() {
        return page == null || page < 1 ? DEFAULT_PAGE : page;
    }

    private int safeSize() {
        if (size == null || size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    private Sort parseSort(Sort defaultSort) {
        if (!StringUtils.hasText(sort)) {
            return defaultSort;
        }
        String[] parts = sort.split(",");
        Sort.Direction direction = parts.length > 1
                ? Sort.Direction.fromString(parts[1].trim())
                : Sort.Direction.ASC;
        return Sort.by(direction, parts[0].trim());
    }
}
