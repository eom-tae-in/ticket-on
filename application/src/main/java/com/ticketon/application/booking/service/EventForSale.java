package com.ticketon.application.booking.service;

import com.ticketon.domain.booking.BookedTicket.BookedSession;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingConsents;
import com.ticketon.domain.booking.BookingSelection;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.SeatAttribute;
import com.ticketon.domain.pricing.BundleProduct;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.PricingErrorCode;
import com.ticketon.domain.pricing.SessionPrice;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 관객이 고르는 행사 — 행사 · 일정 · 도면 · 묶음권을 스냅숏 하나로 읽은 것({@link EventForSaleReader}).
 *
 * @param event          행사
 * @param schedule       일정
 * @param floorPlan      도면
 * @param bundleProducts 지우지 않은 묶음권 상품
 */
record EventForSale(Event event, EventSchedule schedule, FloorPlan floorPlan, List<BundleProduct> bundleProducts) {

    EventForSale {
        bundleProducts = List.copyOf(bundleProducts);
    }

    long eventId() {
        return schedule.eventId();
    }

    /**
     * 고른 회차(와 묶음권).
     *
     * @param sessionIds 묶음권이 아니면 하나
     * @throws NotFoundException 이 행사에 없거나 지운 묶음권이면({@link PricingErrorCode#BUNDLE_PRODUCT_NOT_FOUND})
     */
    BookingSelection selection(List<Long> sessionIds, OptionalLong bundleProductId) {
        if (bundleProductId.isEmpty()) {
            return BookingSelection.session(sessionIds.getFirst());
        }
        return BookingSelection.bundle(bundleProduct(bundleProductId.getAsLong()), sessionIds);
    }

    BookingSelection selectionOf(SeatHold hold) {
        return selection(hold.sessionIds(), hold.bundleProductId());
    }

    /** 그 구역 한 장의 지금 가격 — 회차 가격, 묶음권이면 고른 회차로 확정된 묶음권 가격. */
    Money priceIn(long zoneId, BookingSelection selection) {
        return switch (selection) {
            case BookingSelection.SingleSession(long sessionId) ->
                    SessionPrice.of(floorPlan.zone(zoneId).basePrice(), schedule.session(sessionId).priceAdjustment()).amount();
            case BookingSelection.Bundle(BundleProduct product, List<Long> sessionIds) ->
                    product.priceFor(zoneId, sessionIds, schedule, floorPlan);
        };
    }

    /**
     * 티켓 한 장이 가리키는 회차와 산 때의 회차 가격 — 날짜 순. 일반 티켓은 잠근 가격이 곧 회차 가격이다. 묶음권은 지금 날짜별 가격으로 적되, 자리를 잡은
     * 뒤 주최자가 가격을 내려 합계가 잠근 묶음권 가격보다 작아졌으면 잠근 가격을 날짜별 가격 비율로 나눠 적는다 — 산 가격이 날짜별 합계를 넘지 않게.
     */
    List<BookedSession> bookedSessions(HeldTicket ticket, List<Long> sessionIds) {
        if (sessionIds.size() == 1) {
            return List.of(new BookedSession(sessionIds.getFirst(), new SessionPrice(ticket.basePrice())));
        }
        List<Long> inDateOrder = sessionIds.stream().sorted(Comparator.comparing(id -> schedule.dateOf(id).date())).toList();
        List<Money> dayPrices = inDateOrder.stream()
                .map(id -> SessionPrice.of(floorPlan.zone(ticket.zoneId()).basePrice(), schedule.session(id).priceAdjustment()).amount())
                .toList();
        List<Money> recorded = ticket.basePrice().isGreaterThan(Money.sum(dayPrices))
                ? ticket.basePrice().splitProportionally(dayPrices) : dayPrices;
        return IntStream.range(0, inDateOrder.size())
                .mapToObj(index -> new BookedSession(inDateOrder.get(index), new SessionPrice(recorded.get(index))))
                .toList();
    }

    /** 자리 표기 — 지정석은 "R석 4열 5번", 수량형은 구역 이름이다. 티켓 번호는 결제가 끝나야 생긴다. */
    String placeOf(HeldTicket ticket) {
        String zoneName = floorPlan.zone(ticket.zoneId()).name().value();
        return ticket.seatId().isPresent() ? zoneName + " " + floorPlan.labelOf(ticket.seatId().getAsLong()).value() : zoneName;
    }

    /** 묶음권 이름. 묶음권이 아니면 null, 주최자가 상품을 지워 이름을 알 수 없으면 "묶음권". */
    String bundleNameOf(Booking booking) {
        if (booking.bundleProductId().isEmpty()) {
            return null;
        }
        long productId = booking.bundleProductId().getAsLong();
        return bundleProducts.stream().filter(product -> product.id().orElseThrow() == productId)
                .map(product -> product.terms().name().value()).findFirst().orElse("묶음권");
    }

    /** 이 선점으로 예매할 때 받아야 하는 확인. */
    BookingConsents consentsFor(SeatHold hold) {
        Set<SeatAttribute> attributes = hold.tickets().stream()
                .filter(ticket -> ticket.seatId().isPresent())
                .map(ticket -> floorPlan.seat(ticket.seatId().getAsLong()).attribute())
                .collect(Collectors.toSet());
        return BookingConsents.of(event.cancellationPolicy(), event.bookingSettings().ageRestriction(), attributes);
    }

    private BundleProduct bundleProduct(long bundleProductId) {
        return bundleProducts.stream()
                .filter(product -> product.id().orElseThrow() == bundleProductId)
                .findFirst()
                .orElseThrow(() -> new NotFoundException(PricingErrorCode.BUNDLE_PRODUCT_NOT_FOUND,
                        "행사 " + eventId() + ", 묶음권 " + bundleProductId));
    }
}
