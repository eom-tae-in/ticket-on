package com.ticketon.domain.settlement;

import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.domain.policy.TimePolicy;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 정산 예정일 — 행사가 끝난 날부터 영업일 7일. 환불할 수 있는 기간이 끝나야 돌려줄 돈이 남는다(docs/11 "정산 시점은 행사 종료 후 영업일 7일 이내").
 *
 * @param dueDate 정산을 마쳐야 하는 날
 */
public record SettlementDeadline(LocalDate dueDate) {

    public SettlementDeadline {
        Objects.requireNonNull(dueDate, "dueDate");
    }

    /** @param endedOn 행사가 끝난 날. 모두 취소된 행사는 취소한 날이다 — 그 뒤에는 나갈 환불이 없다 */
    public static SettlementDeadline of(LocalDate endedOn, BusinessDayCalculator businessDayCalculator) {
        return new SettlementDeadline(businessDayCalculator.plusBusinessDays(endedOn, TimePolicy.SETTLEMENT_TARGET.count()));
    }

    /** 남은 영업일이 얼마 없거나 이미 지났는지 — 주최자 심사와 같은 기준이다. */
    public boolean isApproaching(LocalDate today, BusinessDayCalculator businessDayCalculator) {
        return !today.isBefore(dueDate) || businessDayCalculator.businessDaysBetween(today, dueDate)
                <= TimePolicy.ORGANIZER_REVIEW_DEADLINE_APPROACHING_WITHIN.count();
    }
}
