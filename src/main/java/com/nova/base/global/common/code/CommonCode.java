package com.nova.base.global.common.code;

import java.util.Arrays;

/**
 * 공통코드 규약. 공통코드 enum 은 모두 이 인터페이스를 구현한다.
 * <ul>
 *     <li>code: DB 에 저장되는 값 (예: "M")</li>
 *     <li>description: 화면에 보여줄 이름 (예: "남성")</li>
 * </ul>
 * 구현한 enum 은 CommonCodeRegistry 가 자동으로 찾아 /api/v1/common-codes 로 제공한다.
 */
public interface CommonCode {

    String getCode();

    String getDescription();

    /** code 값으로 enum 찾기. 없으면 IllegalArgumentException */
    static <E extends Enum<E> & CommonCode> E fromCode(Class<E> type, String code) {
        return Arrays.stream(type.getEnumConstants())
                .filter(e -> e.getCode().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "알 수 없는 코드입니다. type=" + type.getSimpleName() + ", code=" + code));
    }
}
