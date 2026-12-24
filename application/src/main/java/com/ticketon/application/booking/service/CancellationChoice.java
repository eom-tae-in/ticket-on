package com.ticketon.application.booking.service;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.TicketRefund;
import com.ticketon.domain.booking.TicketRefundCalculator;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * 취소 화면에서 고르는 것 하나 — 지정석은 좌석 하나, 수량형은 같은 예매 건 · 구역 · 회차의 티켓 전부다(docs/08 "부분 취소"). 화면을 그릴 때와 취소할
 * 때 같은 것으로 나눈다.
 *
 * @param members     이것에 든 취소되지 않은 티켓 — 순번 순서
 * @param cancellable 그중 취소할 수 있는 티켓과 환불 — 금액이 높은 것부터
 * @param refusal     하나도 취소할 수 없으면 그 까닭
 */
record CancellationChoice(List<Ticket> members, List<RefundableTicket> cancellable, Optional<BookingErrorCode> refusal) {

    /**
     * 취소하는 시각.
     *
     * @param basis 금액과 마감을 셈하는 시각. 관객이 직접 취소하면 지금이고, 관리자 대신 취소면 문의한 시각이다
     * @param now   지금. 문의한 시각에는 되던 취소도 회차가 시작했으면 관리자도 할 수 없다(docs/08 "관리자 대신 취소")
     */
    record CancellationTime(Instant basis, Instant now) {

        static CancellationTime at(Instant now) {
            return new CancellationTime(now, now);
        }

        private Optional<BookingErrorCode> refusalOf(TicketRefundCalculator calculator, Ticket ticket, boolean entered) {
            return calculator.refusalOf(ticket, entered, basis).or(() -> calculator.refusalOf(ticket, entered, now));
        }
    }

    /** 티켓 한 장과 그 시각에 취소할 때의 환불. */
    record RefundableTicket(Ticket ticket, TicketRefund refund) {
    }

    /**
     * 한 예매 건의 고를 것. 이미 취소된 티켓은 뺀다. 순번 순서다.
     *
     * @param enteredTicketIds 입장한 티켓({@link EnteredTickets})
     */
    static List<CancellationChoice> of(EventForSale sale, TicketPayments payments, List<Ticket> tickets, Set<Long> enteredTicketIds,
            CancellationTime at) {
        TicketRefundCalculator calculator = new TicketRefundCalculator(sale.event().cancellationPolicy(), sale.schedule());
        Map<Object, List<Ticket>> groups = new LinkedHashMap<>();
        tickets.stream().filter(ticket -> !ticket.isCancelled())
                .forEach(ticket -> groups.computeIfAbsent(groupOf(ticket), _ -> new ArrayList<>()).add(ticket));
        return groups.values().stream().map(members -> choiceOf(calculator, payments, members, enteredTicketIds, at)).toList();
    }

    private static Object groupOf(Ticket ticket) {
        return ticket.seatId().isPresent() ? ticket.seatId() : List.of(ticket.zoneId(), ticket.sessionIds());
    }

    private static CancellationChoice choiceOf(TicketRefundCalculator calculator, TicketPayments payments, List<Ticket> members,
            Set<Long> enteredTicketIds, CancellationTime at) {
        Function<Ticket, Optional<BookingErrorCode>> refusalOf =
                ticket -> at.refusalOf(calculator, ticket, enteredTicketIds.contains(ticket.id().orElseThrow()));
        List<Ticket> cancellable = members.stream().filter(ticket -> refusalOf.apply(ticket).isEmpty()).toList();
        if (cancellable.isEmpty()) {
            return new CancellationChoice(members, List.of(), refusalOf.apply(members.getFirst()));
        }
        return new CancellationChoice(members, TicketRefundCalculator.mostExpensiveFirst(cancellable, cancellable.size()).stream()
                .map(ticket -> new RefundableTicket(ticket, calculator.refundOf(ticket,
                        payments.paymentOf(ticket).paidAt().orElseThrow(), false, at.basis())))
                .toList(), Optional.empty());
    }

    static Optional<CancellationChoice> find(Collection<CancellationChoice> choices, long ticketId) {
        return choices.stream().filter(choice -> choice.members.stream().anyMatch(ticket -> ticket.id().orElseThrow() == ticketId)).findFirst();
    }

    Ticket first() {
        return members.getFirst();
    }

    boolean byQuantity() {
        return first().seatId().isEmpty();
    }
}
