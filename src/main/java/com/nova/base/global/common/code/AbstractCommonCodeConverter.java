package com.nova.base.global.common.code;

import jakarta.persistence.AttributeConverter;

/**
 * 공통코드 enum ↔ DB 컬럼 변환기 (enum 이름이 아니라 code 값을 저장).
 * <pre>
 * &#64;Converter
 * public static class JpaConverter extends AbstractCommonCodeConverter&lt;Gender&gt; {
 *     public JpaConverter() { super(Gender.class); }
 * }
 * </pre>
 */
public abstract class AbstractCommonCodeConverter<E extends Enum<E> & CommonCode>
        implements AttributeConverter<E, String> {

    private final Class<E> type;

    protected AbstractCommonCodeConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(E attribute) {
        return attribute == null ? null : attribute.getCode();
    }

    @Override
    public E convertToEntityAttribute(String dbData) {
        return dbData == null ? null : CommonCode.fromCode(type, dbData);
    }
}
