package com.ticketon.application.settlement.query;

import java.time.LocalDate;
import java.util.Objects;

/**
 * 끝났거나 모두 취소돼 정산할 행사 — 관리자 화면에 보일 칸.
 *
 * @param eventId              행사 id
 * @param title                행사 이름
 * @param organizerId          주최자 id
 * @param organizerName        주최자명
 * @param endedOn              끝난 날. 모두 취소된 행사는 취소한 날
 * @param cancelled            모든 회차가 취소됐는지
 * @param compensationUndecided 불가항력 확인이 끝나지 않은 취소가 있는지
 * @param held                 영구 정지된 주최자라 정산을 보류하는지(docs/01 "정지")
 * @param totals               결제 내역의 합
 */
public record ClosedEvent(long eventId, String title, long organizerId, String organizerName, LocalDate endedOn, boolean cancelled,
        boolean compensationUndecided, boolean held, SettlementTotals totals) {

    public ClosedEvent {
        Objects.requireNonNull(endedOn, "endedOn");
        Objects.requireNonNull(totals, "totals");
    }
}
