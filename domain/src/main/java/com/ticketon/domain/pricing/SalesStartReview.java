package com.ticketon.domain.pricing;

import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.Zone;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 판매 시작 직전 검증(docs/03 "행사 만들기 위저드") — 행사 · 일정 · 도면 · 묶음권을 함께 보고 빠진 것을 <b>모두</b> 모은다. 하나씩 막으면 고칠 때마다
 * 다시 눌러 봐야 안다. 묶음권까지 보므로 행사가 아니라 가격에 둔다.
 */
public final class SalesStartReview {

    private SalesStartReview() {
    }

    /**
     * 빠진 것, 위저드 단계 순서대로. 비어 있으면 판매를 시작할 수 있다.
     *
     * @param schedule       그 행사의 일정. 회차 방식을 아직 고르지 않았으면 비어 있다
     * @param bundleProducts 그 행사의 지우지 않은 묶음권 상품
     */
    public static List<SalesStartGap> gapsOf(Event event, Optional<EventSchedule> schedule, FloorPlan floorPlan,
            List<BundleProduct> bundleProducts, Instant now) {
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(now, "now");
        EventPriceTable priceTable = EventPriceTable.of(floorPlan, schedule, bundleProducts);
        Optional<Instant> salesEndsAt = schedule.flatMap(found -> found.salesEndsAt(event.bookingSettings()));
        List<SalesStartGap> gaps = new ArrayList<>();

        addIf(gaps, !event.isBasicInformationComplete(), SalesStartRequirement.POSTER);
        addIf(gaps, salesEndsAt.isEmpty(), SalesStartRequirement.SESSION);
        addIf(gaps, salesEndsAt.filter(endsAt -> !endsAt.isAfter(now)).isPresent(), SalesStartRequirement.BOOKABLE_SESSION);
        addIf(gaps, floorPlan.zones().isEmpty(), SalesStartRequirement.ZONE);
        addNamed(gaps, SalesStartRequirement.SEAT_IN_ZONE, floorPlan.zones().stream()
                .filter(zone -> zone.takesSeats() && floorPlan.seatsIn(zone.id().orElseThrow()).stream().noneMatch(Seat::isActive))
                .map(zone -> zone.name().value())
                .toList());
        addNamed(gaps, SalesStartRequirement.SESSION_PRICE, zonesWithoutPrice(priceTable, floorPlan));
        addNamed(gaps, SalesStartRequirement.SELLABLE_BUNDLE_PRODUCT, priceTable.haltedBundleProducts().stream()
                .map(product -> product.terms().name().value())
                .toList());
        Instant opensAt = event.bookingSettings().bookingOpensAt();
        addIf(gaps, opensAt != null && salesEndsAt.filter(endsAt -> !opensAt.isBefore(endsAt)).isPresent(),
                SalesStartRequirement.OPEN_BEFORE_CLOSE);
        return List.copyOf(gaps);
    }

    private static List<String> zonesWithoutPrice(EventPriceTable priceTable, FloorPlan floorPlan) {
        return priceTable.sessionPrices().stream()
                .filter(sessionPrice -> sessionPrice.price().isEmpty())
                .map(EventPriceTable.SessionZonePrice::zoneId)
                .distinct()
                .map(floorPlan::zone)
                .map(Zone::name)
                .map(name -> name.value())
                .toList();
    }

    private static void addIf(List<SalesStartGap> gaps, boolean missing, SalesStartRequirement requirement) {
        if (missing) {
            gaps.add(new SalesStartGap(requirement, List.of()));
        }
    }

    private static void addNamed(List<SalesStartGap> gaps, SalesStartRequirement requirement, List<String> names) {
        if (!names.isEmpty()) {
            gaps.add(new SalesStartGap(requirement, names));
        }
    }
}
