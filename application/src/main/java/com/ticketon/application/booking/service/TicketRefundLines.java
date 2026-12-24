package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancellationFormResult.TicketRefundLine;
import com.ticketon.domain.booking.TicketRefund;
import com.ticketon.domain.ticket.Ticket;

/** 티켓과 환불 → 화면의 환불 한 줄. 취소와 변경이 함께 쓴다. */
final class TicketRefundLines {

    private TicketRefundLines() {
    }

    static TicketRefundLine of(Ticket ticket, TicketRefund refund) {
        return new TicketRefundLine(ticket.paidAmount().won(), ticket.partiallyRefundedAmount().won(), ticket.appliedDiscountKind(),
                refund.viewingDate(), refund.daysBefore(), refund.deductionRate().value(), refund.deduction().won(),
                ticket.isExemptFromDeduction(), refund.refundAmount().won(), refund.compensation().won());
    }
}
