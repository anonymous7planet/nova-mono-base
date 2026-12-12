package com.nova.base.domain.member.dto;

import com.nova.base.global.common.request.SearchRequestDto;

/**
 * 회원 목록 검색 요청. 공통 검색 요청(페이징 + keyword)을 그대로 상속.
 * 회원 전용 검색 조건이 생기면 여기에 필드를 추가한다.
 */
public class MemberSearchRequest extends SearchRequestDto {
}
