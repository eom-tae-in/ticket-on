package com.ticketon.application.settlement.port.in;

import com.ticketon.application.settlement.query.SettlementDeduction;
import com.ticketon.application.settlement.query.SettlementTotals;
import com.ticketon.application.settlement.query.ZoneSales;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.SettlementAmounts;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * 주최자 정산 화면.
 *
 * @param state                지금 어디까지 왔는지
 * @param dueDate              정산 예정일. 끝나는 날을 아직 모르면 null
 * @param completedAt          정산을 마친 시각. 마치기 전이면 null
 * @param cancelled            모든 회차가 취소된 행사인지 — 예정일을 취소한 날부터 센다
 * @param firstDate            정산 대상 기간의 첫날. 회차가 없으면 null
 * @param lastDate             정산 대상 기간의 마지막 날. 회차가 없으면 null
 * @param totals               판매 집계
 * @param amounts              정산 내역. 마친 정산이면 그때의 금액이다
 * @param deductions           배상과 지연 환급의 까닭
 * @param sales                회차 · 구역별 판매액
 * @param compensationUndecided 불가항력 확인을 기다리는 취소가 있는지. 배상액이 바뀔 수 있다
 * @param openReceivable       이 주최자가 지금 내야 할 미수금
 */
public record EventSettlementResult(State state, LocalDate dueDate, Instant completedAt, boolean cancelled, LocalDate firstDate,
        LocalDate lastDate, SettlementTotals totals, SettlementAmounts amounts, List<SettlementDeduction> deductions, List<ZoneSales> sales,
        boolean compensationUndecided, Money openReceivable) {

    public EventSettlementResult {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(totals, "totals");
        Objects.requireNonNull(amounts, "amounts");
        Objects.requireNonNull(openReceivable, "openReceivable");
        deductions = List.copyOf(deductions);
        sales = List.copyOf(sales);
    }

    /** 정산이 어디까지 왔는지. */
    public enum State {

        /** 행사가 아직 끝나지 않았다. 금액은 지금까지의 것이다. */
        BEFORE_END,

        /** 정산 대기. */
        PENDING,

        COMPLETED
    }
}
