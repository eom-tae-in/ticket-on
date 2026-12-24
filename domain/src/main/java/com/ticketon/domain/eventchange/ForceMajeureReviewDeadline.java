package com.ticketon.domain.eventchange;

import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.domain.policy.TimePolicy;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 불가항력 확인을 마쳐야 하는 날 — 그 행사의 정산 목표일이다. 배상을 정하지 않으면 정산을 완료할 수 없다(docs/04 "불가항력이면 배상이 없습니다", docs/11).
 *
 * @param dueDate 행사가 끝난 날(모두 취소됐으면 취소한 날)부터 영업일 7일
 */
public record ForceMajeureReviewDeadline(LocalDate dueDate) {

    public ForceMajeureReviewDeadline {
        Objects.requireNonNull(dueDate, "dueDate");
    }

    /** @param endedOn 행사의 마지막 날. 모두 취소됐으면 취소한 날 */
    public static ForceMajeureReviewDeadline of(LocalDate endedOn, BusinessDayCalculator businessDayCalculator) {
        return new ForceMajeureReviewDeadline(businessDayCalculator.plusBusinessDays(endedOn, TimePolicy.SETTLEMENT_TARGET.count()));
    }

    /** 남은 영업일이 얼마 없거나 이미 지났는지 — 주최자 심사와 같은 기준이다. */
    public boolean isApproaching(LocalDate today, BusinessDayCalculator businessDayCalculator) {
        return !today.isBefore(dueDate) || businessDayCalculator.businessDaysBetween(today, dueDate)
                <= TimePolicy.ORGANIZER_REVIEW_DEADLINE_APPROACHING_WITHIN.count();
    }
}
