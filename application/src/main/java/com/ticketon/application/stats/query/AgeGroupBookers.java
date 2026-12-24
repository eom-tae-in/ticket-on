package com.ticketon.application.stats.query;

import com.ticketon.domain.booking.BookerAgeGroup;
import java.util.Objects;

/**
 * 한 연령대의 예매자 수 — 비율을 내는 데만 쓰고 바깥으로 내보내지 않는다(docs/11 "통계 — 연령대").
 *
 * @param sessionId 회차. 행사 전체를 센 것이면 null
 * @param bookers   살아 있는 예매 티켓이 있는 계정 수. 여러 장을 사도 한 명이다
 */
public record AgeGroupBookers(Long sessionId, BookerAgeGroup ageGroup, int bookers) {

    public AgeGroupBookers {
        Objects.requireNonNull(ageGroup, "ageGroup");
    }
}
