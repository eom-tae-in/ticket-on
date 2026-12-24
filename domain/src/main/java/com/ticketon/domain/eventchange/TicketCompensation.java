package com.ticketon.domain.eventchange;

import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.pricing.Money;
import java.util.List;
import java.util.Objects;

/**
 * 한 예매 건에 줄 배상 한 줄 — 같은 까닭으로 환불한 티켓들의 배상을 더한 것이다. 주최자 사정이면 바로 내역에 남기고, 불가항력이면 관리자가 확인할
 * 때까지 이대로 보류한다(docs/04 "불가항력이면 배상이 없습니다").
 *
 * @param refundCause 배상이 붙은 환불의 까닭
 * @param ticketIds   배상하는 티켓, 순번 순서
 * @param amount      배상액 — 티켓마다 10%를 원 미만 버림으로 구해 더한다
 */
public record TicketCompensation(PaymentHistoryCause refundCause, List<Long> ticketIds, Money amount) {

    public TicketCompensation {
        Objects.requireNonNull(refundCause, "refundCause");
        ticketIds = List.copyOf(ticketIds);
        if (ticketIds.isEmpty()) {
            throw new IllegalArgumentException("배상하는 티켓이 없습니다: " + refundCause);
        }
        if (amount.isZero()) {
            throw new IllegalArgumentException("배상액은 1원 이상이어야 합니다: " + refundCause);
        }
    }
}
