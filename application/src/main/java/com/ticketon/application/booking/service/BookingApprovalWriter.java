package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.domain.booking.BookedTicket;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.SeatHoldStatus;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 승인의 앞뒤를 저장하는 트랜잭션들. <b>결제 업체를 부르는 동안에는 트랜잭션을 열어 두지 않는다</b> — 승인을 요청한다고 먼저 저장하고(확인 필요), 답을 받은 뒤
 * 다른 트랜잭션에서 결과를 저장한다. 그 사이 서버가 멈추면 확인 필요로 남아 나중에 맞춘다(#75). 결과를 저장하는 두 메서드는 부르는 쪽이 읽은 뒤 결제
 * 상태가 바뀌었으면 아무것도 하지 않는다 — 웹훅과 화면이 함께 결과를 들고 와도 한 번만 반영된다.
 * <p>
 * <b>잠금 순서</b> — (승인됐으면) 회차 줄 → 선점 줄 → 예매 건 줄 → 재고 줄 → 쿠폰 줄.
 */
@Component
class BookingApprovalWriter {

    private final EventScheduleRepository scheduleRepository;
    private final SeatHoldRepository seatHoldRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final CouponRepository couponRepository;
    private final ChangedWhilePaying changedWhilePaying;
    private final HeldStock heldStock;
    private final UnsettledBookings unsettledBookings;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    BookingApprovalWriter(EventScheduleRepository scheduleRepository, SeatHoldRepository seatHoldRepository,
            BookingRepository bookingRepository, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, CouponRepository couponRepository, ChangedWhilePaying changedWhilePaying,
            HeldStock heldStock, UnsettledBookings unsettledBookings, TokenGenerator tokenGenerator, Clock clock) {
        this.scheduleRepository = scheduleRepository;
        this.seatHoldRepository = seatHoldRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.couponRepository = couponRepository;
        this.changedWhilePaying = changedWhilePaying;
        this.heldStock = heldStock;
        this.unsettledBookings = unsettledBookings;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    /**
     * 저장한 뒤의 예매 건과 선점.
     *
     * @param booking 예매 건
     * @param hold    그 선점
     * @param changed 이 호출이 바꿨는지 — false면 다른 요청이 먼저 바꿔 알림을 다시 보내지 않는다
     * @param tickets 이 호출이 발급한 티켓
     */
    record Settlement(Booking booking, SeatHold hold, boolean changed, List<Ticket> tickets) {
    }

    /**
     * 승인을 요청한다고 저장한다. 결제 대기가 아니면 그대로 둔다. 결제 시간이 끝났어도 아직 정리하지 않은 선점이면 요청한다 — 자리가 그대로 있다.
     *
     * @return {@code changed}가 true일 때만 결제 업체에 승인을 요청한다
     */
    @Transactional
    public Settlement requestApproval(Booking found, String paymentKey, Money paid) {
        SeatHold hold = lockHold(found);
        Booking booking = lock(found);
        if (booking.status() != BookingPaymentStatus.AWAITING_PAYMENT) {
            return new Settlement(booking, hold, false, List.of());
        }
        booking.requestApproval(paymentKey, paid, clock.instant());
        bookingRepository.update(booking);
        return new Settlement(booking, hold, true, List.of());
    }

    /**
     * 승인됐다 — 티켓을 발급하고 자리를 팔고 내역에 결제 줄을 남긴다. 쓴 쿠폰은 그대로 쓴 것이다.
     *
     * @throws SeatsLostException 결제하는 사이 회차가 취소됐거나 자리를 확정할 수 없으면 — 아무것도 저장하지 않는다. 부르는 쪽이 전액 환불한다
     */
    @Transactional
    public Settlement complete(Booking found) {
        boolean sessionsOpen = scheduleRepository.lockForSale(found.sessionIds());
        SeatHold hold = lockHold(found);
        Booking booking = lock(found);
        if (booking.status() != found.status()) {
            return new Settlement(booking, hold, false, List.of());
        }
        if (!sessionsOpen) {
            throw new SeatsLostException("예매 건 " + booking.id().orElseThrow() + " — 결제하는 사이 취소된 회차: " + found.sessionIds());
        }
        if (hold.status() != SeatHoldStatus.ACTIVE) {
            throw new SeatsLostException("선점 " + booking.seatHoldId() + " — 이미 끝남: " + hold.status());
        }
        Instant now = clock.instant();
        booking.confirmPaid(now);
        bookingRepository.update(booking);
        List<Ticket> tickets = ticketRepository.addAll(booking.eventId(), changedWhilePaying.exempt(booking, ticketsOf(booking)));
        heldStock.sell(hold, tickets);
        hold.complete();
        seatHoldRepository.update(hold);
        paymentHistoryRepository.appendNew(PaymentHistory.startWithBookingPayment(tickets, now));
        return new Settlement(booking, hold, true, tickets);
    }

    /** 결제하지 못했다 — 쿠폰을 돌려주고 자리는 지킨 채 남은 시간을 되살린다. 그 사이 결제 시간이 끝났으면 자리를 푼다. */
    @Transactional
    public Settlement fail(Booking found, BookingPaymentFailure failure) {
        SeatHold hold = lockHold(found);
        Booking booking = lock(found);
        if (booking.status() != found.status()) {
            return new Settlement(booking, hold, false, List.of());
        }
        Instant now = clock.instant();
        if (hold.isPaymentOverdueAt(now)) {
            heldStock.release(hold, hold.expireUnpaid(now));
        } else {
            hold.failPayment(now);
        }
        seatHoldRepository.update(hold);
        unsettledBookings.fail(booking, failure, now);
        return new Settlement(booking, hold, true, List.of());
    }

    /**
     * 승인은 났는데 자리를 확정하지 못해 전액을 돌려줬다 — 티켓을 발급하자마자 결제 오류 환불로 취소하고 내역에 결제와 환불을 남긴다. 쿠폰도 돌려준다. 결제
     * 업체에서 환불이 끝난 뒤에 부른다.
     */
    @Transactional
    public Settlement recordPaymentErrorRefund(Booking found) {
        SeatHold hold = lockHold(found);
        Booking booking = lock(found);
        if (booking.status() != found.status()) {
            return new Settlement(booking, hold, false, List.of());
        }
        Instant now = clock.instant();
        booking.confirmPaid(now);
        bookingRepository.update(booking);
        heldStock.releaseWhatRemains(hold, hold.endForPaymentError());
        seatHoldRepository.update(hold);
        List<Ticket> tickets = ticketRepository.addAll(booking.eventId(), ticketsOf(booking));
        PaymentHistory history = PaymentHistory.startWithBookingPayment(tickets, now);
        for (Ticket ticket : tickets) {
            ticket.cancel(TicketCancellationReason.PAYMENT_ERROR_REFUND, now);
            ticketRepository.update(ticket);
        }
        history.recordCancellationRefund(tickets, booking.amount(), now);
        paymentHistoryRepository.appendNew(history);
        couponRepository.returnUse(booking.id().orElseThrow(), now);
        return new Settlement(booking, hold, true, tickets);
    }

    private SeatHold lockHold(Booking booking) {
        return seatHoldRepository.findByIdForUpdate(booking.seatHoldId())
                .orElseThrow(() -> new IllegalStateException("예매 건의 선점이 없습니다: " + booking.seatHoldId()));
    }

    private Booking lock(Booking booking) {
        return bookingRepository.findByIdForUpdate(booking.id().orElseThrow()).orElseThrow();
    }

    private List<Ticket> ticketsOf(Booking booking) {
        TicketParentNumber number = TicketParentNumber.of(booking.number().value());
        return IntStream.range(0, booking.tickets().size())
                .mapToObj(index -> {
                    BookedTicket booked = booking.tickets().get(index);
                    List<TicketSession> sessions = booked.sessions().stream()
                            .map(session -> TicketSession.purchased(session.sessionId(), session.price())).toList();
                    return Ticket.issueForBooking(booking.id().orElseThrow(), number, index + 1, booked.zoneId(), booked.seatId(), sessions,
                            booked.price(), QrKey.issue(tokenGenerator.urlSafe(QrKey.LENGTH)));
                })
                .toList();
    }
}
