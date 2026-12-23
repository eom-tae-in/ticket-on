package com.ticketon.application.event.query;

import com.ticketon.domain.event.EventType;
import java.util.Objects;

/**
 * 공개 행사 목록을 추리고 줄 세우는 조건.
 *
 * @param type         유형. 고르지 않았으면 null
 * @param categoryName 카테고리 이름 — 정식 카테고리나 "기타". 고르지 않았으면 null
 * @param keyword      행사명 · 주최자명에서 찾을 말. 찾지 않으면 null
 * @param sort         정렬
 */
public record PublicEventListCondition(EventType type, String categoryName, String keyword, PublicEventSort sort) {

    public PublicEventListCondition {
        Objects.requireNonNull(sort, "sort");
    }
}
