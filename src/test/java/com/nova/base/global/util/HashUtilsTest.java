package com.nova.base.global.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HashUtilsTest {

    @Test
    @DisplayName("SHA-256: 같은 입력은 같은 64자 해시")
    void sha256() {
        assertThat(HashUtils.sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
                .hasSize(64);
    }

    @Test
    @DisplayName("랜덤 문자열: URL 안전 문자만, 매번 다름")
    void random() {
        String a = HashUtils.randomUrlSafe(32);
        String b = HashUtils.randomUrlSafe(32);

        assertThat(a).matches("^[A-Za-z0-9_-]{43}$");
        assertThat(a).isNotEqualTo(b);
    }
}
