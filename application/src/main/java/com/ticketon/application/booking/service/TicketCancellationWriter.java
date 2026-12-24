package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancelTicketsCommand;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.service.CancellationChoice.CancellationTime;
import com.ticketon.application.booking.service.CancellationChoice.RefundableTicket;
import com.ticketon.application.booking.service.RefundWriter.TicketRefundAmount;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.payment.PaymentRefund;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.TicketCancellationKind;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 티켓을 취소하는 트랜잭션 — 티켓을 취소하고, 자리를 풀고, 쿠폰을 돌려주고, 내역과 돌려줄 돈을 남긴다. 결제 업체에는 끝난 뒤에 요청한다
 * ({@link RefundSender}).
 * <p>
 * <b>잠금 순서</b> — 예매 건 줄(id 순) → 티켓 줄 → 재고 줄 → 쿠폰 줄.
 */
@Component
class TicketCancellationWriter {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final RefundWriter refundWriter;
    private final ChangingTickets changingTickets;
    private final CouponRepository couponRepository;
    private final SoldStock soldStock;
    private final EnteredTickets enteredTickets;
    private final Clock clock;

    TicketCancellationWriter(BookingRepository bookingRepository, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, RefundWriter refundWriter, ChangingTickets changingTickets,
            CouponRepository couponRepository, SoldStock soldStock, EnteredTickets enteredTickets, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.refundWriter = refundWriter;
        this.changingTickets = changingTickets;
        this.couponRepository = couponRepository;
        this.soldStock = soldStock;
        this.enteredTickets = enteredTickets;
        this.clock = clock;
    }

    /**
     * 예매 건 하나에서 취소한 것.
     *
     * @param compensation 배상 합계 — 출연자가 바뀐 표만 있다
     * @param refunds      결제 업체에 요청할 환불 — 돈을 받은 결제마다 하나. 돌려줄 돈이 0원이면 비어 있다
     */
    record CancelledTickets(Booking booking, List<Ticket> tickets, Money refundAmount, Money compensation, List<PaymentRefund> refunds) {
    }

    /** 잠근 예매 건의 티켓 중 이번에 취소할 것. */
    private record Selected(TicketPayments payments, int liveTicketCount, List<RefundableTicket> tickets) {
    }

    /** 관객이 고른 티켓을 취소한다. 고른 것이 하나라도 막히면 던져 모두 되돌린다. */
    @Transactional
    public List<CancelledTickets> cancelByAudience(EventForSale sale, CancelTicketsCommand command) {
        Instant now = clock.instant();
        List<CancelTicketsCommand.Choice> remaining = new ArrayList<>(command.choices());
        List<Selected> selected = new ArrayList<>();
        for (long bookingId : bookingRepository.findPaidIds(sale.eventId(), command.account().id())) {
            Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
            select(sale, booking, remaining, CancellationTime.at(now)).ifPresent(selected::add);
        }
        requireAllFound(remaining, "계정 " + command.account().id());
        requireExpectedAmount(command.expectedReturnAmount(), selected);
        return cancel(sale, selected, TicketCancellationReason.AUDIENCE_CANCELLATION, now);
    }

    /** 관리자가 예매 건 하나에서 고른 티켓을 문의한 시각의 규정대로 취소한다. 부르는 쪽의 트랜잭션에 낀다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public CancelledTickets cancelByAdmin(EventForSale sale, long bookingId, List<CancelTicketsCommand.Choice> choices, long expectedReturnAmount,
            Instant inquiredAt) {
        Instant now = clock.instant();
        List<CancelTicketsCommand.Choice> remaining = new ArrayList<>(choices);
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
        List<Selected> selected = select(sale, booking, remaining, new CancellationTime(inquiredAt, now)).stream().toList();
        requireAllFound(remaining, "예매 건 " + bookingId);
        requireExpectedAmount(expectedReturnAmount, selected);
        return cancel(sale, selected, TicketCancellationReason.ADMIN_ACTION, now).getFirst();
    }

    private static void requireAllFound(List<CancelTicketsCommand.Choice> remaining, String owner) {
        if (!remaining.isEmpty()) {
            throw new ConflictException(BookingErrorCode.CANCELLATION_CHOICE_OUTDATED, owner + "의 취소되지 않은 티켓이 아님: " + remaining);
        }
    }

    /** 이 예매 건에서 고른 것을 찾아 남은 선택에서 뺀다. */
    private Optional<Selected> select(EventForSale sale, Booking booking, List<CancelTicketsCommand.Choice> remaining,
            CancellationTime at) {
        List<Ticket> tickets = ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, booking.id().orElseThrow());
        TicketPayments payments = changingTickets.paymentsOf(booking);
        List<CancellationChoice> choices = new ArrayList<>(
                CancellationChoice.of(sale, payments, tickets, enteredTickets.idsAmong(tickets), at));
        List<RefundableTicket> cancelling = new ArrayList<>();
        for (CancelTicketsCommand.Choice requested : List.copyOf(remaining)) {
            Optional<CancellationChoice> found = CancellationChoice.find(choices, requested.ticketId());
            if (found.isEmpty()) {
                continue;
            }
            CancellationChoice choice = found.get();
            choice.refusal().ifPresent(reason -> {
                throw new RuleViolationException(reason, "티켓 " + requested.ticketId());
            });
            if (requested.count() > choice.cancellable().size()) {
                throw new ConflictException(BookingErrorCode.CANCELLATION_CHOICE_OUTDATED,
                        "티켓 " + requested.ticketId() + ": " + requested.count() + "매 > " + choice.cancellable().size() + "매");
            }
            cancelling.addAll(choice.cancellable().subList(0, requested.count()));
            choices.remove(choice);
            remaining.remove(requested);
        }
        return cancelling.isEmpty() ? Optional.empty()
                : Optional.of(new Selected(payments, (int) tickets.stream().filter(ticket -> !ticket.isCancelled()).count(), cancelling));
    }

    private static void requireExpectedAmount(long expectedReturnAmount, List<Selected> selected) {
        Money returned = Money.sum(selected.stream().flatMap(booking -> booking.tickets().stream())
                .map(ticket -> ticket.refund().totalReturned()).toList());
        if (returned.won() != expectedReturnAmount) {
            throw new ConflictException(BookingErrorCode.CANCELLATION_REFUND_CHANGED,
                    "화면 " + expectedReturnAmount + "원, 지금 " + returned);
        }
    }

    private List<CancelledTickets> cancel(EventForSale sale, List<Selected> selected, TicketCancellationReason reason, Instant now) {
        List<Ticket> all = selected.stream().flatMap(booking -> booking.tickets().stream()).map(RefundableTicket::ticket).toList();
        for (Ticket ticket : all) {
            ticket.cancel(reason, now);
            ticketRepository.update(ticket);
        }
        soldStock.giveBack(sale.schedule(), all);
        return selected.stream().map(booking -> settle(booking, reason, now)).toList();
    }

    /** 쿠폰을 돌려주고 내역과 환불을 남긴다. 출연자가 바뀐 표는 배상 한 줄을 더 남긴다(docs/08 "출연자 변경"). */
    private CancelledTickets settle(Selected selected, TicketCancellationReason reason, Instant now) {
        Booking booking = selected.payments().booking();
        long bookingId = booking.id().orElseThrow();
        List<Ticket> tickets = selected.tickets().stream().map(RefundableTicket::ticket).toList();
        Money refundAmount = Money.sum(selected.tickets().stream().map(ticket -> ticket.refund().refundAmount()).toList());
        if (TicketCancellationKind.ofCancellation(selected.liveTicketCount(), tickets.size()).returnsCoupon()) {
            couponRepository.returnUse(bookingId, now);
        }
        if (refundAmount.isZero()) {
            return new CancelledTickets(booking, tickets, refundAmount, Money.ZERO, List.of());
        }
        PaymentHistory history = paymentHistoryRepository.findByBooking(bookingId).orElseThrow();
        history.recordCancellationRefund(tickets, refundAmount, now);
        Money compensation = compensate(history, selected.tickets(), reason, now);
        paymentHistoryRepository.appendNew(history);
        List<PaymentRefund> refunds = refundWriter.add(selected.payments(), selected.tickets().stream()
                .map(ticket -> new TicketRefundAmount(ticket.ticket(), ticket.refund().refundAmount())).toList(), reason.label(), now);
        return new CancelledTickets(booking, tickets, refundAmount, compensation, refunds);
    }

    private static Money compensate(PaymentHistory history, List<RefundableTicket> cancelled, TicketCancellationReason reason, Instant now) {
        List<RefundableTicket> compensated = cancelled.stream().filter(ticket -> !ticket.refund().compensation().isZero()).toList();
        if (compensated.isEmpty()) {
            return Money.ZERO;
        }
        Money compensation = Money.sum(compensated.stream().map(ticket -> ticket.refund().compensation()).toList());
        history.recordCompensation(PaymentHistoryCause.cancellation(reason), compensated.stream().map(RefundableTicket::ticket).toList(),
                compensation, now);
        return compensation;
    }
}
