package com.ticketon.application.settlement.query;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * 정산에서 빼는 배상 · 지연 환급 한 줄 — 같은 까닭끼리 모은다("배상 12/11 출연자 변경 · 취소 9장").
 *
 * @param cause   까닭
 * @param dates   대상 티켓의 관람일, 날짜 순
 * @param tickets 티켓 수
 * @param amount  금액(원)
 */
public record SettlementDeduction(Cause cause, List<LocalDate> dates, int tickets, long amount) {

    public SettlementDeduction {
        Objects.requireNonNull(cause, "cause");
        dates = List.copyOf(dates);
    }

    /** 배상과 지연 환급이 나간 까닭. */
    public enum Cause {

        /** 출연자가 바뀐 표를 관객이 취소하거나 그날을 포기했다. */
        PERFORMER_CHANGE,

        SESSION_CANCELLED,

        EVENT_CANCELLED,

        PERFORMANCE_STOPPED,

        /** 배상이 아니라 지연 환급이다. */
        PERFORMANCE_DELAY
    }
}
