package com.nova.base.global.common.code;

import com.nova.base.domain.member.type.Gender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommonCodeTest {

    private final Gender.JpaConverter converter = new Gender.JpaConverter();

    @Test
    @DisplayName("code 값으로 enum 을 찾는다")
    void fromCode() {
        assertThat(CommonCode.fromCode(Gender.class, "M")).isEqualTo(Gender.MALE);
    }

    @Test
    @DisplayName("없는 code 면 IllegalArgumentException")
    void fromCodeUnknown() {
        assertThatThrownBy(() -> CommonCode.fromCode(Gender.class, "X"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Gender");
    }

    @Test
    @DisplayName("JPA 변환기: enum → DB 에는 code 로 저장")
    void toDatabase() {
        assertThat(converter.convertToDatabaseColumn(Gender.FEMALE)).isEqualTo("F");
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }

    @Test
    @DisplayName("JPA 변환기: DB code → enum")
    void toEntity() {
        assertThat(converter.convertToEntityAttribute("M")).isEqualTo(Gender.MALE);
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
