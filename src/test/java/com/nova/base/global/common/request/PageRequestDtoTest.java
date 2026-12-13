package com.nova.base.global.common.request;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageRequestDtoTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    @DisplayName("값이 없으면 기본값: 1페이지(0-index), 20개, 기본 정렬")
    void defaults() {
        PageRequestDto request = new PageRequestDto();

        Pageable pageable = request.toPageable(Sort.by(Sort.Direction.DESC, "id"));

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    @DisplayName("page 는 1부터 받아서 Pageable 에선 0부터로 바꾼다")
    void pageIsOneBased() {
        PageRequestDto request = new PageRequestDto();
        request.setPage(3);
        request.setSize(10);

        Pageable pageable = request.toPageable();

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(10);
    }

    @Test
    @DisplayName("sort=name,asc 를 정렬로 변환")
    void parseSort() {
        PageRequestDto request = new PageRequestDto();
        request.setSort("name,asc");

        Sort sort = request.toPageable(Sort.by("id")).getSort();

        assertThat(sort.getOrderFor("name").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(sort.getOrderFor("id")).isNull();
    }

    @Test
    @DisplayName("size 가 100 을 넘으면 검증 실패")
    void sizeOverMax() {
        PageRequestDto request = new PageRequestDto();
        request.setSize(101);

        assertThat(validator.validate(request))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("size");
    }

    @Test
    @DisplayName("sort 형식이 틀리면 검증 실패")
    void invalidSort() {
        PageRequestDto request = new PageRequestDto();
        request.setSort("name;drop table");

        assertThat(validator.validate(request))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("sort");
    }

    @Test
    @DisplayName("SearchRequestDto: 공백 키워드는 검색어 없음으로 처리")
    void blankKeyword() {
        SearchRequestDto request = new SearchRequestDto();
        request.setKeyword("   ");

        assertThat(request.hasKeyword()).isFalse();
        assertThat(request.trimmedKeyword()).isNull();
    }
}
