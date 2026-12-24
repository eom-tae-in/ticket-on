package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.application.booking.service.BookingApprovalWriter.Settlement;
import com.ticketon.application.booking.service.RefundWriter.TicketRefundAmount;
import com.ticketon.application.inventory.port.out.SeatHoldingPort;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.domain.booking.BookedTicket;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingChange;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.SeatHoldStatus;
import com.ticketon.domain.error.DomainException;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentRefund;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentNumber;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 변경의 새 결제가 승인된 뒤를 저장하는 트랜잭션 — <b>새 티켓을 발급하고 기존 티켓을 취소하는 일이 한 번에 끝난다</b>. 둘 다 잃거나 둘 다 갖는 순간이
 * 없다(docs/08 "변경 중에는 기존 좌석을 유지합니다").
 * <p>
 * <b>환불액은 결제를 요청한 시각으로 계산한다</b> — 관객이 확인한 금액이다. 결제하는 사이 자정을 넘겨도 바뀌지 않는다.
 * <p>
 * <b>잠금 순서</b> — (승인됐으면) 회차 줄 → 선점 줄 → 예매 건 줄(바꿀 예매 건이 먼저) → 티켓 줄 → 재고 줄.
 */
@Component
class ChangeApprovalWriter {

    private final EventScheduleRepository scheduleRepository;
    private final SeatHoldRepository seatHoldRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final SeatHoldingPort seatHoldingPort;
    private final ChangingTickets changingTickets;
    private final ChangedWhilePaying changedWhilePaying;
    private final HeldStock heldStock;
    private final SoldStock soldStock;
    private final RefundWriter refundWriter;
    private final UnsettledBookings unsettledBookings;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    ChangeApprovalWriter(EventScheduleRepository scheduleRepository, SeatHoldRepository seatHoldRepository,
            BookingRepository bookingRepository, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, SeatHoldingPort seatHoldingPort, ChangingTickets changingTickets,
            ChangedWhilePaying changedWhilePaying, HeldStock heldStock, SoldStock soldStock, RefundWriter refundWriter,
            UnsettledBookings unsettledBookings,
            TokenGenerator tokenGenerator, Clock clock) {
        this.scheduleRepository = scheduleRepository;
        this.seatHoldRepository = seatHoldRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.seatHoldingPort = seatHoldingPort;
        this.changingTickets = changingTickets;
        this.changedWhilePaying = changedWhilePaying;
        this.heldStock = heldStock;
        this.soldStock = soldStock;
        this.refundWriter = refundWriter;
        this.unsettledBookings = unsettledBookings;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    /**
     * 바꾼 결과.
     *
     * @param settlement 새 결제와 선점, 새 티켓
     * @param booking    바꾼 예매 건. 이 호출이 바꾸지 않았으면 null
     * @param change     바꾼 계산. 이 호출이 바꾸지 않았으면 null
     * @param refunds    결제 업체에 요청할 기존 티켓의 환불 — 돈을 받은 결제마다 하나
     */
    record CompletedChange(Settlement settlement, Booking booking, BookingChange change, List<PaymentRefund> refunds) {
    }

    /**
     * 승인됐다 — 새 티켓을 같은 예매 건에 발급하고, 기존 티켓을 취소하고, 자리를 맞바꾸고, 내역에 환불과 결제 줄을 남긴다.
     *
     * @throws SeatsLostException 결제하는 사이 새 회차가 취소됐거나, 새 자리를 확정할 수 없거나 바꿀 티켓이 그 사이 취소됐으면 — 아무것도 저장하지 않는다. 부르는 쪽이 새 결제를 전액 환불한다
     */
    @Transactional
    public CompletedChange complete(EventForSale sale, Booking found) {
        boolean sessionsOpen = scheduleRepository.lockForSale(found.sessionIds());
        SeatHold hold = lockHold(found);
        if (hold.status() != SeatHoldStatus.ACTIVE) {
            Booking payment = lock(found);
            if (payment.status() != found.status()) {
                return unchanged(payment, hold);
            }
            throw new SeatsLostException("선점 " + payment.seatHoldId() + " — 이미 끝남: " + hold.status());
        }
        ChangingTickets.Change changing = changeAsRequested(sale, hold, found);
        Booking payment = lock(found);
        if (payment.status() != found.status()) {
            return unchanged(payment, hold);
        }
        if (!sessionsOpen) {
            throw new SeatsLostException("변경 결제 " + payment.id().orElseThrow() + " — 결제하는 사이 취소된 회차: " + found.sessionIds());
        }
        Instant now = clock.instant();
        payment.confirmPaid(now);
        bookingRepository.update(payment);

        BookingChange change = changing.change();
        List<Ticket> replaced = change.tickets().stream().map(BookingChange.ChangedTicket::replaced).toList();
        List<Ticket> issued = ticketRepository.addAll(payment.eventId(), changedWhilePaying.exempt(payment, newTickets(changing, payment, replaced)));
        for (Ticket ticket : replaced) {
            ticket.cancel(TicketCancellationReason.SEAT_CHANGE, now);
            ticketRepository.update(ticket);
        }
        swapStock(sale, hold, issued, replaced);
        hold.complete();
        seatHoldRepository.update(hold);
        bookingRepository.recordChangeIssued(payment.id().orElseThrow(), issued.stream().map(ticket -> ticket.id().orElseThrow()).toList());
        PaymentHistory history = paymentHistoryRepository.findByBooking(changing.booking().id().orElseThrow()).orElseThrow();
        history.recordChange(replaced, change.refundAmount(), issued, now);
        paymentHistoryRepository.appendNew(history);
        List<PaymentRefund> refunds = refundWriter.add(changing.payments(), change.tickets().stream()
                .map(ticket -> new TicketRefundAmount(ticket.replaced(), ticket.refund().refundAmount())).toList(),
                TicketCancellationReason.SEAT_CHANGE.label(), now);
        return new CompletedChange(new Settlement(payment, hold, true, issued), changing.booking(), change, refunds);
    }

    /** 바꾸지 못해 새 결제를 전액 돌려줬다 — 결제를 실패로 끝내고 새로 잡은 자리를 푼다. 바꿀 티켓은 그대로다. 결제 업체에서 환불이 끝난 뒤에 부른다. */
    @Transactional
    public Settlement recordRefunded(Booking found) {
        SeatHold hold = lockHold(found);
        Booking payment = lock(found);
        if (payment.status() != found.status()) {
            return new Settlement(payment, hold, false, List.of());
        }
        heldStock.releaseWhatRemains(hold, hold.endForPaymentError());
        seatHoldRepository.update(hold);
        unsettledBookings.fail(payment, BookingPaymentFailure.CHANGE_REFUNDED, clock.instant());
        return new Settlement(payment, hold, true, List.of());
    }

    private static CompletedChange unchanged(Booking payment, SeatHold hold) {
        return new CompletedChange(new Settlement(payment, hold, false, List.of()), null, null, List.of());
    }

    /** 결제를 요청한 시각으로 다시 계산한다. 그 사이 바꿀 티켓이 취소됐으면 바꿀 것이 없다. */
    private ChangingTickets.Change changeAsRequested(EventForSale sale, SeatHold hold, Booking payment) {
        try {
            return changingTickets.lock(sale, hold, payment.requestedAt());
        } catch (DomainException refused) {
            throw new SeatsLostException("바꿀 티켓을 바꿀 수 없음: 예매 건 " + payment.id().orElseThrow() + ", " + refused.getMessage());
        }
    }

    /** 바꾼 예매 건의 순번에 이어 발급한다 — 티켓 번호는 "0091-5"처럼 이어진다. 기존 티켓의 공제 면제를 짝지어 옮긴다. */
    private List<Ticket> newTickets(ChangingTickets.Change changing, Booking payment, List<Ticket> replaced) {
        long bookingId = changing.booking().id().orElseThrow();
        TicketParentNumber number = TicketParentNumber.of(changing.booking().number().value());
        int lastSequence = changing.all().stream().mapToInt(Ticket::sequence).max().orElseThrow();
        return IntStream.range(0, payment.tickets().size())
                .mapToObj(index -> {
                    BookedTicket booked = payment.tickets().get(index);
                    List<TicketSession> sessions = booked.sessions().stream()
                            .map(session -> TicketSession.purchased(session.sessionId(), session.price())).toList();
                    Ticket ticket = Ticket.issueForBooking(bookingId, number, lastSequence + index + 1, booked.zoneId(), booked.seatId(),
                            sessions, booked.price(), QrKey.issue(tokenGenerator.urlSafe(QrKey.LENGTH)));
                    ticket.inheritDeductionExemptionsFrom(replaced.get(index));
                    return ticket;
                })
                .toList();
    }

    /** 새 자리를 팔고 옛 자리를 푼다. 만질 재고 줄을 회차 순서로 먼저 잠근다 — 서로의 회차로 옮기는 두 관객이 기다리다 막히지 않게. */
    private void swapStock(EventForSale sale, SeatHold hold, List<Ticket> issued, List<Ticket> replaced) {
        Map<Long, List<Ticket>> bySession = new TreeMap<>();
        Stream.concat(issued.stream(), replaced.stream()).forEach(ticket -> ticket.sessionIds()
                .forEach(sessionId -> bySession.computeIfAbsent(sessionId, _ -> new ArrayList<>()).add(ticket)));
        bySession.forEach((sessionId, tickets) -> {
            Set<Long> seatIds = tickets.stream().filter(ticket -> ticket.seatId().isPresent()).map(ticket -> ticket.seatId().getAsLong())
                    .collect(Collectors.toSet());
            Set<Long> zoneIds = tickets.stream().filter(ticket -> ticket.seatId().isEmpty()).map(Ticket::zoneId).collect(Collectors.toSet());
            seatHoldingPort.lock(sessionId, seatIds, zoneIds);
        });
        heldStock.sell(hold, issued);
        soldStock.giveBack(sale.schedule(), replaced);
    }

    private SeatHold lockHold(Booking payment) {
        return seatHoldRepository.findByIdForUpdate(payment.seatHoldId())
                .orElseThrow(() -> new IllegalStateException("예매 건의 선점이 없습니다: " + payment.seatHoldId()));
    }

    private Booking lock(Booking payment) {
        return bookingRepository.findByIdForUpdate(payment.id().orElseThrow()).orElseThrow();
    }
}
