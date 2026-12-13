package com.nova.base.domain.member.repository;

import static com.nova.base.domain.member.entity.QMember.member;

import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberRole;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.global.querydsl.QuerydslSortUtils;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.util.StringUtils;

/**
 * 회원 QueryDSL 구현.
 * <p>
 * 조건 메서드가 null 을 돌려주면 where 절에서 빠진다 → 들어온 조건만으로 쿼리가 만들어진다.
 * Soft Delete 된 회원은 Hibernate 가 자동으로 제외한다.
 */
@RequiredArgsConstructor
public class MemberRepositoryCustomImpl implements MemberRepositoryCustom {

    private static final Map<String, ComparableExpressionBase<?>> SORTABLE_FIELDS = Map.of(
            "id", member.id,
            "email", member.email,
            "name", member.name,
            "createdAt", member.createdAt,
            "updatedAt", member.updatedAt);

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<Member> search(MemberSearchCondition condition, Pageable pageable) {
        BooleanExpression[] where = {
            keywordContains(condition.keyword()),
            statusEq(condition.status()),
            roleEq(condition.role()),
            genderEq(condition.gender())
        };

        List<Member> content = queryFactory
                .selectFrom(member)
                .where(where)
                .orderBy(QuerydslSortUtils.toOrderSpecifiers(pageable.getSort(), SORTABLE_FIELDS))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        // count 쿼리는 필요할 때만 실행 (마지막 페이지 등에서는 생략)
        JPAQuery<Long> countQuery =
                queryFactory.select(member.count()).from(member).where(where);
        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression keywordContains(String keyword) {
        return StringUtils.hasText(keyword) ? member.name.contains(keyword).or(member.email.contains(keyword)) : null;
    }

    private BooleanExpression statusEq(MemberStatus status) {
        return status != null ? member.status.eq(status) : null;
    }

    private BooleanExpression roleEq(MemberRole role) {
        return role != null ? member.role.eq(role) : null;
    }

    private BooleanExpression genderEq(Gender gender) {
        return gender != null ? member.gender.eq(gender) : null;
    }
}
