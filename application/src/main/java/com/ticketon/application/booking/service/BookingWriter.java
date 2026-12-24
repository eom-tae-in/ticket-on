package com.ticketon.application.booking.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.booking.port.in.RequestBookingCommand;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.booking.BookedTicket;
import com.ticketon.domain.booking.BookerAgeGroup;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingAccess;
import com.ticketon.domain.booking.BookingEligibilityJudge;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.BookingPrice;
import com.ticketon.domain.pricing.Coupon;
import com.ticketon.domain.pricing.PricingErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예매 건을 만드는 트랜잭션 — 앞의 결제 대기 예매 건을 끝내고, 쿠폰을 쓰고, 결제 타이머를 연다. 하나라도 막히면 모두 되돌린다.
 * <p>
 * <b>잠금 순서</b> — 선점 줄 → 예매 건 줄 → 쿠폰 줄. 쿠폰 줄은 그 행사의 여러 관객이 함께 쓰므로 맨 뒤에 잡는다.
 */
@Component
class BookingWriter {

    private final SeatHoldRepository seatHoldRepository;
    private final BookingRepository bookingRepository;
    private final AudienceAccountRepository audienceAccountRepository;
    private final CouponRepository couponRepository;
    private final CouponEntry couponEntry;
    private final OwnTicketReader ownTicketReader;
    private final UnsettledBookings unsettledBookings;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    BookingWriter(SeatHoldRepository seatHoldRepository, BookingRepository bookingRepository,
            AudienceAccountRepository audienceAccountRepository, CouponRepository couponRepository, CouponEntry couponEntry,
            OwnTicketReader ownTicketReader, UnsettledBookings unsettledBookings, TokenGenerator tokenGenerator, Clock clock) {
        this.seatHoldRepository = seatHoldRepository;
        this.bookingRepository = bookingRepository;
        this.audienceAccountRepository = audienceAccountRepository;
        this.couponRepository = couponRepository;
        this.couponEntry = couponEntry;
        this.ownTicketReader = ownTicketReader;
        this.unsettledBookings = unsettledBookings;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    /** 결제창을 열 예매 건과 그 선점. */
    record OpenedPayment(Booking booking, SeatHold hold) {
    }

    @Transactional
    public OpenedPayment request(EventForSale sale, RequestBookingCommand command) {
        long accountId = command.account().id();
        // 계정 줄이 먼저다. 회원 탈퇴가 티켓이 없는 것을 확인한 사이에 새 결제를 열지 못한다
        AudienceAccount audience = audienceAccountRepository.findByIdForUpdate(accountId).orElseThrow();
        SeatHold hold = seatHoldRepository.findByIdForUpdate(command.holdId())
                .filter(found -> found.audienceAccountId() == accountId && found.replacement().isEmpty())
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.SEAT_HOLD_NOT_FOUND,
                        "선점 " + command.holdId() + ", 계정 " + accountId));
        Instant now = clock.instant();
        hold.requireReadyToPayAt(now);
        unsettledBookings.closeForRestart(hold, now);
        requireStillEligible(sale, hold, audience, now);
        sale.consentsFor(hold).requireAllIn(command.agreedConsents());

        Optional<Coupon> coupon = couponEntry.find(hold.eventId(), accountId, command.couponCode(), now);
        BookingPrice price = BookingPrice.calculate(hold.tickets().stream().map(HeldTicket::beforeDiscount).toList(),
                coupon.map(Coupon::discount));
        hold.openPayment(now);
        seatHoldRepository.update(hold);
        Booking booking = bookingRepository.add(Booking.request(new BookingNumber(tokenGenerator.digits(BookingNumber.LENGTH)), hold,
                BookerAgeGroup.of(audience.personalInformation().birthDate(), firstDateOf(sale, hold)), ticketsOf(sale, hold, price),
                command.agreedConsents(), now));
        if (coupon.isPresent() && price.usesCoupon()) {
            use(coupon.get(), booking, now);
        }
        return new OpenedPayment(booking, hold);
    }

    /** 고르는 사이 판매가 멈췄거나 이용 정지됐을 수 있어 결제 직전에 다시 본다. */
    private void requireStillEligible(EventForSale sale, SeatHold hold, AudienceAccount audience, Instant now) {
        BookingEligibilityJudge.forNewBooking(sale.event(), sale.schedule(), audience,
                        ownTicketReader.ticketsIn(sale.eventId(), hold.audienceAccountId()), BookingAccess.EVENT_PAGE)
                .atTicketChoice(sale.selectionOf(hold), hold.tickets().size(), now)
                .requireEligible();
    }

    private void use(Coupon coupon, Booking booking, Instant now) {
        long couponId = coupon.id().orElseThrow();
        if (!couponRepository.use(couponId, coupon.discount(), booking.audienceAccountId(), booking.id().orElseThrow(), now)) {
            throw new RuleViolationException(PricingErrorCode.COUPON_USES_EXHAUSTED, "쿠폰 " + couponId + " — 그 사이 다 씀");
        }
    }

    private static List<BookedTicket> ticketsOf(EventForSale sale, SeatHold hold, BookingPrice price) {
        return IntStream.range(0, hold.tickets().size())
                .mapToObj(index -> {
                    HeldTicket held = hold.tickets().get(index);
                    return new BookedTicket(held.zoneId(), held.seatId(), sale.bookedSessions(held, hold.sessionIds()),
                            price.tickets().get(index));
                })
                .toList();
    }

    private static LocalDate firstDateOf(EventForSale sale, SeatHold hold) {
        return hold.sessionIds().stream().map(sessionId -> sale.schedule().dateOf(sessionId).date()).min(LocalDate::compareTo).orElseThrow();
    }
}
