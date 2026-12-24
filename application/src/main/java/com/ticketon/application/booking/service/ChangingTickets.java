package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingAccess;
import com.ticketon.domain.booking.BookingChange;
import com.ticketon.domain.booking.BookingChangeCalculator;
import com.ticketon.domain.booking.BookingEligibilityJudge;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.TicketReplacement;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.Discount;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** 변경에서 바꿀 티켓을 찾고 금액을 계산한다. 화면을 그릴 때, 결제를 요청할 때, 승인된 뒤에 같은 계산을 쓴다({@link BookingChangeCalculator}). */
@Component
class ChangingTickets {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final CouponRepository couponRepository;
    private final EnteredTickets enteredTickets;

    ChangingTickets(BookingRepository bookingRepository, TicketRepository ticketRepository, CouponRepository couponRepository,
            EnteredTickets enteredTickets) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.couponRepository = couponRepository;
        this.enteredTickets = enteredTickets;
    }

    /**
     * 변경 하나의 앞과 뒤.
     *
     * @param booking  바꿀 티켓이 든 예매 건
     * @param all      그 예매 건의 티켓 전부 — 취소된 것도
     * @param payments 티켓마다 돈을 받은 결제
     * @param change   바꾸는 계산 — 관객이 고른 순서
     */
    record Change(Booking booking, List<Ticket> all, TicketPayments payments, BookingChange change) {
    }

    static BookingChangeCalculator calculatorOf(EventForSale sale) {
        return new BookingChangeCalculator(sale.event().bookingSettings(), sale.event().cancellationPolicy(), sale.schedule());
    }

    /** @throws NotFoundException 변경하려고 잡은 선점이 아니면({@link BookingErrorCode#SEAT_HOLD_NOT_FOUND}) */
    static TicketReplacement replacementOf(SeatHold hold) {
        return hold.replacement().orElseThrow(() -> new NotFoundException(BookingErrorCode.SEAT_HOLD_NOT_FOUND,
                "변경하려고 잡은 선점이 아님: " + hold.id().orElseThrow()));
    }

    /** 예매 자격 판정 — 변경이면 바꿀 티켓을 뺀 매수로 보고 변경의 문구를 쓴다. */
    static BookingEligibilityJudge judge(EventForSale sale, AudienceAccount audience, List<Ticket> ownTickets,
            Optional<TicketReplacement> replacement) {
        if (replacement.isEmpty()) {
            return BookingEligibilityJudge.forNewBooking(sale.event(), sale.schedule(), audience, ownTickets, BookingAccess.EVENT_PAGE);
        }
        List<Ticket> replaced = ownTickets.stream().filter(ticket -> replacement.get().ticketIds().contains(ticket.id().orElseThrow())).toList();
        return BookingEligibilityJudge.forChange(sale.event(), sale.schedule(), audience, ownTickets, replaced, BookingAccess.EVENT_PAGE);
    }

    /**
     * 고른 티켓을 고른 순서대로.
     *
     * @throws ConflictException 그 예매 건의 유효한 티켓이 아니면({@link BookingErrorCode#CHANGE_CHOICE_OUTDATED})
     */
    static List<Ticket> chosen(List<Ticket> tickets, TicketReplacement replacement) {
        return replacement.ticketIds().stream()
                .map(id -> tickets.stream().filter(ticket -> ticket.id().orElseThrow() == id && !ticket.isCancelled()).findFirst()
                        .orElseThrow(() -> new ConflictException(BookingErrorCode.CHANGE_CHOICE_OUTDATED,
                                "예매 건 " + replacement.bookingId() + ", 티켓 " + id)))
                .toList();
    }

    /** 잠그지 않고 계산한다 — 화면에 보일 때. */
    Change read(EventForSale sale, SeatHold hold, Instant at) {
        TicketReplacement replacement = replacementOf(hold);
        return change(sale, bookingRepository.findById(replacement.bookingId()).orElseThrow(),
                ticketRepository.findByParent(TicketParentKind.BOOKING, replacement.bookingId()), hold, at);
    }

    /** 예매 건과 티켓을 잠그고 계산한다. 선점 줄을 먼저 잠갔어야 한다. */
    Change lock(EventForSale sale, SeatHold hold, Instant at) {
        TicketReplacement replacement = replacementOf(hold);
        Booking booking = bookingRepository.findByIdForUpdate(replacement.bookingId()).orElseThrow();
        return change(sale, booking, ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, replacement.bookingId()), hold, at);
    }

    TicketPayments paymentsOf(Booking booking) {
        return new TicketPayments(booking, bookingRepository.findChangePaymentsByNewTicket(booking.id().orElseThrow()));
    }

    /**
     * 바꿀 티켓과 새 자리를 앞에서부터 한 장씩 짝짓는다.
     *
     * @throws RuleViolationException 새 자리를 고르는 사이 입장했으면({@link BookingErrorCode#CHANGE_AFTER_ENTRY})
     */
    private Change change(EventForSale sale, Booking booking, List<Ticket> tickets, SeatHold hold, Instant at) {
        List<Ticket> replaced = chosen(tickets, replacementOf(hold));
        if (!enteredTickets.idsAmong(replaced).isEmpty()) {
            throw new RuleViolationException(BookingErrorCode.CHANGE_AFTER_ENTRY, "선점 " + hold.id().orElseThrow());
        }
        List<HeldTicket> chosenSeats = hold.tickets();
        TicketPayments payments = paymentsOf(booking);
        Optional<Discount> usedDiscount = couponRepository.findUsedDiscount(booking.id().orElseThrow());
        BookingChangeCalculator calculator = calculatorOf(sale);
        return new Change(booking, tickets, payments, new BookingChange(IntStream.range(0, replaced.size())
                .mapToObj(index -> calculator.change(replaced.get(index), payments.paymentOf(replaced.get(index)).paidAt().orElseThrow(),
                        chosenSeats.get(index).beforeDiscount(), usedDiscount, at))
                .toList()));
    }
}
