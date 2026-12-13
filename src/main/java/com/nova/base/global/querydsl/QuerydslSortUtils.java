package com.nova.base.global.querydsl;

import com.nova.base.global.exception.CommonErrorCode;
import com.nova.base.global.exception.InvalidValueException;
import com.querydsl.core.types.Order;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import java.util.Map;
import org.springframework.data.domain.Sort;

/**
 * Spring {@link Sort} → QueryDSL {@link OrderSpecifier} 변환.
 * <p>
 * 정렬할 수 있는 필드를 화이트리스트(Map)로 받아, 허용하지 않은 필드는 400(C001)으로 막는다.
 * (아무 필드나 정렬하게 두면 오류·성능 문제가 생길 수 있음)
 */
public final class QuerydslSortUtils {

    private QuerydslSortUtils() {}

    public static OrderSpecifier<?>[] toOrderSpecifiers(
            Sort sort, Map<String, ? extends ComparableExpressionBase<?>> sortableFields) {
        return sort.stream()
                .map(order -> toOrderSpecifier(order, sortableFields))
                .toArray(OrderSpecifier[]::new);
    }

    private static OrderSpecifier<?> toOrderSpecifier(
            Sort.Order order, Map<String, ? extends ComparableExpressionBase<?>> sortableFields) {
        ComparableExpressionBase<?> path = sortableFields.get(order.getProperty());
        if (path == null) {
            throw new InvalidValueException(
                    CommonErrorCode.INVALID_INPUT,
                    "정렬할 수 없는 필드입니다: " + order.getProperty() + " (가능: " + String.join(", ", sortableFields.keySet())
                            + ")");
        }
        return new OrderSpecifier<>(order.isAscending() ? Order.ASC : Order.DESC, path);
    }
}
