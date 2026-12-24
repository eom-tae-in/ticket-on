package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.ForfeitBundleDayCommand;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.service.RefundWriter.TicketRefundAmount;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BundleDayForfeit;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.payment.PaymentRefund;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 묶음권 하루를 포기하는 트랜잭션 — 그 회차에 포기 표시를 붙이고, 그날 자리를 풀고, 그날 몫과 배상을 내역에 남긴다. 티켓은 그대로 유효하다. 결제 업체에는 끝난
 * 뒤에 요청한다({@link RefundSender}).
 * <p>
 * <b>잠금 순서</b>는 취소({@link TicketCancellationWriter})와 같다 — 예매 건 줄 → 티켓 줄 → 재고 줄.
 */
@Component
class BundleDayForfeitWriter {

    private static final String REFUND_REASON = "출연자가 바뀐 날 포기";

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final RefundWriter refundWriter;
    private final BundleDayForfeits bundleDayForfeits;
    private final EnteredTickets enteredTickets;
    private final SoldStock soldStock;
    private final Clock clock;

    BundleDayForfeitWriter(BookingRepository bookingRepository, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, RefundWriter refundWriter, BundleDayForfeits bundleDayForfeits,
            EnteredTickets enteredTickets, SoldStock soldStock, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.refundWriter = refundWriter;
        this.bundleDayForfeits = bundleDayForfeits;
        this.enteredTickets = enteredTickets;
        this.soldStock = soldStock;
        this.clock = clock;
    }

    /**
     * 포기한 날 하나.
     *
     * @param refunds 결제 업체에 요청할 환불. 돌려줄 돈이 0원이면 비어 있다
     */
    record ForfeitedDay(Ticket ticket, long sessionId, BundleDayForfeit amounts, List<PaymentRefund> refunds) {
    }

    /** @throws RuleViolationException 포기할 수 없는 날이면 */
    @Transactional
    public ForfeitedDay forfeit(EventForSale sale, long bookingId, ForfeitBundleDayCommand command) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
        Ticket ticket = ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, bookingId).stream()
                .filter(own -> own.id().orElseThrow() == command.ticketId()).findFirst().orElseThrow();
        long sessionId = command.sessionId();
        Instant now = clock.instant();
        bundleDayForfeits.of(sale, enteredTickets.sessionsOf(List.of(ticket))).refusalOf(ticket, booking, sessionId, now).ifPresent(reason -> {
            throw new RuleViolationException(reason, "티켓 " + command.ticketId() + ", 회차 " + sessionId);
        });
        BundleDayForfeit amounts = BundleDayForfeit.of(ticket, sessionId);
        ticket.forfeitSession(sessionId, now);
        if (!amounts.refundAmount().isZero()) {
            record(bookingId, ticket, sessionId, amounts, now);
            ticket.recordPartialRefund(amounts.refundAmount());
        }
        ticketRepository.update(ticket);
        soldStock.giveBackDay(ticket, sessionId);
        // 묶음권은 변경할 수 없어 돈을 받은 결제가 늘 그 예매 건이다
        List<PaymentRefund> refunds = refundWriter.add(new TicketPayments(booking, Map.of()),
                List.of(new TicketRefundAmount(ticket, amounts.refundAmount())), REFUND_REASON, now);
        return new ForfeitedDay(ticket, sessionId, amounts, refunds);
    }

    private void record(long bookingId, Ticket ticket, long sessionId, BundleDayForfeit amounts, Instant now) {
        PaymentHistory history = paymentHistoryRepository.findByBooking(bookingId).orElseThrow();
        history.recordBundleDayRefund(List.of(ticket), sessionId, now);
        if (!amounts.compensation().isZero()) {
            history.recordCompensation(PaymentHistoryCause.bundleDayShare(sessionId), List.of(ticket), amounts.compensation(), now);
        }
        paymentHistoryRepository.appendNew(history);
    }
}
