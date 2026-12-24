package com.ticketon.application.booking.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.booking.port.in.BookingFormResult;
import com.ticketon.application.booking.port.in.BookingFormResult.ConsentResult;
import com.ticketon.application.booking.port.in.BookingFormResult.PricedTicketResult;
import com.ticketon.application.booking.port.in.GetBookingFormQuery;
import com.ticketon.application.booking.port.in.GetBookingFormUseCase;
import com.ticketon.domain.account.AudiencePersonalInformation;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.pricing.BookingPrice;
import com.ticketon.domain.pricing.Coupon;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.TicketPrice;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/** 결제 화면에 보일 것을 읽는다. 아무것도 바꾸지 않는다 — 쿠폰은 결제를 요청할 때 쓴다. */
@Service
public class GetBookingFormService implements GetBookingFormUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final AudienceAccountRepository audienceAccountRepository;
    private final CouponEntry couponEntry;
    private final Clock clock;

    GetBookingFormService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader,
            AudienceAccountRepository audienceAccountRepository, CouponEntry couponEntry, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.audienceAccountRepository = audienceAccountRepository;
        this.couponEntry = couponEntry;
        this.clock = clock;
    }

    @Override
    public BookingFormResult get(GetBookingFormQuery query) {
        Instant now = clock.instant();
        long accountId = query.account().id();
        SeatHold hold = ownSeatHoldReader.readForNewBooking(query.account(), query.holdId());
        hold.requireReadyToPayAt(now);
        EventForSale sale = eventForSaleReader.read(hold.eventId());
        Optional<Coupon> coupon = couponEntry.find(hold.eventId(), accountId, query.couponCode(), now);
        BookingPrice price = BookingPrice.calculate(hold.tickets().stream().map(HeldTicket::beforeDiscount).toList(),
                coupon.map(Coupon::discount));
        AudiencePersonalInformation booker = audienceAccountRepository.findById(accountId).orElseThrow().personalInformation();
        List<PricedTicketResult> tickets = IntStream.range(0, hold.tickets().size())
                .mapToObj(index -> ticket(sale, hold.tickets().get(index), price.tickets().get(index)))
                .toList();
        Money couponDiscount = Money.sum(price.tickets().stream()
                .filter(ticket -> ticket.discountKind() == DiscountKind.COUPON).map(TicketPrice::discountAmount).toList());
        List<ConsentResult> consents = sale.consentsFor(hold).required().stream()
                .map(consent -> new ConsentResult(consent.item(), consent.text())).toList();
        return new BookingFormResult(hold.id().orElseThrow(), hold.timeLeftAt(now).toSeconds(), tickets, price.usesCoupon(),
                couponDiscount.won(), price.total().won(), booker.name(), booker.phoneNumber().masked(), consents);
    }

    private static PricedTicketResult ticket(EventForSale sale, HeldTicket held, TicketPrice price) {
        return new PricedTicketResult(sale.floorPlan().zone(held.zoneId()).name().value(), sale.placeOf(held), price.basePrice().won(),
                price.discountKind(), price.price().won());
    }
}
