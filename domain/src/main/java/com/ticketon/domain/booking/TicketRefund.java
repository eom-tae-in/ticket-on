package com.ticketon.domain.booking;

import com.ticketon.domain.policy.Percent;
import com.ticketon.domain.policy.QuantityPolicy;
import com.ticketon.domain.pricing.Money;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 티켓 한 장을 취소할 때 돌려줄 금액 — {@link TicketRefundCalculator}가 계산한다(docs/08).
 * <pre>
 * 환불액 = 기준 금액 − 공제액          공제액 = 기준 금액 × 공제율, 원 미만 버림
 * 50,000원, 관람일 3일 전 → 공제 10,000원(20%) → 환불 40,000원
 * </pre>
 * <b>배상은 환불액에 넣지 않는다</b> — 돌려준 입장료가 아니라 주최자가 따로 부담하는 돈이라 결제·환불 내역에도 따로 남는다(docs/08 "주최자
 * 귀책"). 관객에게 실제로 돌아가는 돈은 {@link #totalReturned}다.
 *
 * @param viewingDate   공제 기준일 — 남아 있는 회차 중 가장 이른 날짜
 * @param daysBefore    취소 기준 시각부터 공제 기준일까지 남은 달력 일수. 당일이 0
 * @param deductionRate 적용한 공제율 — 공제 면제와 예매 직후 예외면 0%
 * @param baseAmount    기준 금액 = 결제 금액 − 이미 돌려준 부분 금액
 * @param compensation  배상액 — 출연자 변경 권리가 붙은 티켓만, 그 밖에는 0원
 */
public record TicketRefund(LocalDate viewingDate, long daysBefore, Percent deductionRate, Money baseAmount, Money compensation) {

    public TicketRefund {
        Objects.requireNonNull(viewingDate, "viewingDate");
        Objects.requireNonNull(deductionRate, "deductionRate");
        Objects.requireNonNull(baseAmount, "baseAmount");
        Objects.requireNonNull(compensation, "compensation");
        if (daysBefore < 0) {
            throw new IllegalArgumentException("관람일까지 남은 일수는 0 이상이어야 합니다: " + daysBefore);
        }
    }

    static TicketRefund of(LocalDate viewingDate, long daysBefore, Percent deductionRate, Money baseAmount, boolean compensated) {
        return new TicketRefund(viewingDate, daysBefore, deductionRate, baseAmount,
                compensated ? baseAmount.percentShare(QuantityPolicy.COMPENSATION_RATE) : Money.ZERO);
    }

    /** 배상을 뺀 같은 환불 — 변경은 그 회차를 포기하는 것이 아니라 배상이 붙지 않는다(docs/08 "공제 면제가 붙은 티켓"). */
    TicketRefund withoutCompensation() {
        return new TicketRefund(viewingDate, daysBefore, deductionRate, baseAmount, Money.ZERO);
    }

    /** 공제액(취소 수수료) — 원 미만은 버린다. 올리면 관객이 손해다. */
    public Money deduction() {
        return baseAmount.percentShare(deductionRate);
    }

    /** 환불액 — 배상은 들어 있지 않다. */
    public Money refundAmount() {
        return baseAmount.minus(deduction());
    }

    /** 관객에게 돌아가는 돈 전부 — 환불액 + 배상액. */
    public Money totalReturned() {
        return refundAmount().plus(compensation);
    }
}
