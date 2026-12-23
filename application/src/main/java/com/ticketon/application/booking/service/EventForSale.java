package com.ticketon.application.booking.service;

import com.ticketon.domain.booking.BookingSelection;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.pricing.BundleProduct;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.PricingErrorCode;
import com.ticketon.domain.pricing.SessionPrice;
import java.util.List;
import java.util.OptionalLong;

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

    private BundleProduct bundleProduct(long bundleProductId) {
        return bundleProducts.stream()
                .filter(product -> product.id().orElseThrow() == bundleProductId)
                .findFirst()
                .orElseThrow(() -> new NotFoundException(PricingErrorCode.BUNDLE_PRODUCT_NOT_FOUND,
                        "행사 " + eventId() + ", 묶음권 " + bundleProductId));
    }
}
