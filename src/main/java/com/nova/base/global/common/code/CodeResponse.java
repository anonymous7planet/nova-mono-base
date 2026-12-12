package com.nova.base.global.common.code;

/**
 * 공통코드 1건 응답.
 *
 * @param name        enum 이름 (API 요청/응답에 쓰는 값, 예: MALE)
 * @param code        DB 저장 값 (예: M)
 * @param description 화면 표시 이름 (예: 남성)
 */
public record CodeResponse(String name, String code, String description) {

    public static <E extends Enum<E> & CommonCode> CodeResponse from(E e) {
        return new CodeResponse(e.name(), e.getCode(), e.getDescription());
    }
}
