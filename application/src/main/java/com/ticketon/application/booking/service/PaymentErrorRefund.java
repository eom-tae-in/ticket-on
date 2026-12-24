package com.ticketon.application.booking.service;

import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellation;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.util.List;

/** 결제 오류 환불인지 가린다 — 결제 완료여도 티켓이 모두 결제 오류 환불로 취소됐으면 예매되지 않은 것이다. */
final class PaymentErrorRefund {

    private PaymentErrorRefund() {
    }

    static boolean appliedTo(List<Ticket> tickets) {
        return tickets.stream().allMatch(ticket -> ticket.cancellation().map(TicketCancellation::reason)
                .filter(TicketCancellationReason.PAYMENT_ERROR_REFUND::equals).isPresent());
    }
}
