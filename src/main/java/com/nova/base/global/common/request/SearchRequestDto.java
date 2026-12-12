package com.nova.base.global.common.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.util.StringUtils;

/**
 * 공통 검색 요청 = 페이징 + 키워드.
 */
@Getter
@Setter
public class SearchRequestDto extends PageRequestDto {

    @Schema(description = "검색어", example = "홍길동")
    @Size(max = 100, message = "keyword 는 100자 이하여야 합니다.")
    private String keyword;

    public boolean hasKeyword() {
        return StringUtils.hasText(keyword);
    }

    /** 앞뒤 공백 제거한 검색어 (없으면 null) */
    public String trimmedKeyword() {
        return hasKeyword() ? keyword.trim() : null;
    }
}
