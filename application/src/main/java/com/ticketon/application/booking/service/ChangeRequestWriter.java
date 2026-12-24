package com.ticketon.application.booking.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.booking.port.in.RequestBookingChangeCommand;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.booking.BookedTicket;
import com.ticketon.domain.booking.BookerAgeGroup;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingChange;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 변경의 새 결제를 만드는 트랜잭션 — 금액을 다시 계산해 화면과 견주고 결제 타이머를 연다. 바꿀 티켓은 건드리지 않는다.
 * <p>
 * <b>잠금 순서</b> — 선점 줄 → 예매 건 줄(바꿀 예매 건이 먼저) → 티켓 줄.
 */
@Component
class ChangeRequestWriter {

    private final SeatHoldRepository seatHoldRepository;
    private final BookingRepository bookingRepository;
    private final AudienceAccountRepository audienceAccountRepository;
    private final ChangingTickets changingTickets;
    private final OwnTicketReader ownTicketReader;
    private final UnsettledBookings unsettledBookings;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    ChangeRequestWriter(SeatHoldRepository seatHoldRepository, BookingRepository bookingRepository,
            AudienceAccountRepository audienceAccountRepository, ChangingTickets changingTickets, OwnTicketReader ownTicketReader,
            UnsettledBookings unsettledBookings, TokenGenerator tokenGenerator, Clock clock) {
        this.seatHoldRepository = seatHoldRepository;
        this.bookingRepository = bookingRepository;
        this.audienceAccountRepository = audienceAccountRepository;
        this.changingTickets = changingTickets;
        this.ownTicketReader = ownTicketReader;
        this.unsettledBookings = unsettledBookings;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    @Transactional
    public BookingWriter.OpenedPayment request(EventForSale sale, RequestBookingChangeCommand command) {
        long accountId = command.account().id();
        // 계정 줄이 먼저다. 회원 탈퇴가 티켓이 없는 것을 확인한 사이에 새 결제를 열지 못한다
        AudienceAccount audience = audienceAccountRepository.findByIdForUpdate(accountId).orElseThrow();
        SeatHold hold = seatHoldRepository.findByIdForUpdate(command.holdId())
                .filter(found -> found.audienceAccountId() == accountId)
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.SEAT_HOLD_NOT_FOUND,
                        "선점 " + command.holdId() + ", 계정 " + accountId));
        Instant now = clock.instant();
        ChangingTickets.replacementOf(hold);
        hold.requireReadyToPayAt(now);
        ChangingTickets.Change changing = changingTickets.lock(sale, hold, now);
        unsettledBookings.closeForRestart(hold, now);
        ChangingTickets.judge(sale, audience, ownTicketReader.ticketsIn(sale.eventId(), accountId), hold.replacement())
                .atTicketChoice(sale.selectionOf(hold), hold.tickets().size(), now)
                .requireEligible();
        sale.consentsFor(hold).requireAllIn(command.agreedConsents());
        requireExpectedAmounts(command, changing.change());

        hold.openPayment(now);
        seatHoldRepository.update(hold);
        Booking booking = bookingRepository.add(Booking.request(new BookingNumber(tokenGenerator.digits(BookingNumber.LENGTH)), hold,
                BookerAgeGroup.of(audience.personalInformation().birthDate(), sale.schedule().dateOf(hold.sessionIds().getFirst()).date()),
                ticketsOf(sale, hold, changing.change()), command.agreedConsents(), now));
        return new BookingWriter.OpenedPayment(booking, hold);
    }

    private static void requireExpectedAmounts(RequestBookingChangeCommand command, BookingChange change) {
        if (change.refundAmount().won() != command.expectedRefundAmount() || change.paymentAmount().won() != command.expectedPaymentAmount()) {
            throw new ConflictException(BookingErrorCode.CHANGE_AMOUNT_CHANGED, "화면 환불 " + command.expectedRefundAmount() + "원, 결제 "
                    + command.expectedPaymentAmount() + "원, 지금 환불 " + change.refundAmount() + ", 결제 " + change.paymentAmount());
        }
    }

    private static List<BookedTicket> ticketsOf(EventForSale sale, SeatHold hold, BookingChange change) {
        return IntStream.range(0, hold.tickets().size())
                .mapToObj(index -> {
                    HeldTicket held = hold.tickets().get(index);
                    return new BookedTicket(held.zoneId(), held.seatId(), sale.bookedSessions(held, hold.sessionIds()),
                            change.tickets().get(index).newPrice());
                })
                .toList();
    }
}
