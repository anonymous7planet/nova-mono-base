package com.nova.base.global.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class MaskingUtilsTest {

    @ParameterizedTest(name = "{0} → {1}")
    @DisplayName("이메일 마스킹")
    @CsvSource({
            "hong@nova.com, ho**@nova.com",
            "a@nova.com, a@nova.com",
            "not-email, not-email"
    })
    void maskEmail(String input, String expected) {
        assertThat(MaskingUtils.maskEmail(input)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @DisplayName("이름 마스킹")
    @CsvSource({
            "홍길동, 홍*동",
            "홍길, 홍*",
            "남궁길동, 남**동",
            "홍, 홍"
    })
    void maskName(String input, String expected) {
        assertThat(MaskingUtils.maskName(input)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @DisplayName("전화번호 마스킹")
    @CsvSource({
            "010-1234-5678, 010-****-5678",
            "01012345678, 010****5678",
            "010-123-4567, 010-***-4567"
    })
    void maskPhone(String input, String expected) {
        assertThat(MaskingUtils.maskPhone(input)).isEqualTo(expected);
    }
}
