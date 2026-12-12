package com.nova.base.global.common.response;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * 목록(페이징) 공통 응답. Spring 의 Page 객체를 그대로 내보내지 않고 필요한 값만 담는다.
 *
 * @param page 현재 페이지 (1부터 시작)
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
