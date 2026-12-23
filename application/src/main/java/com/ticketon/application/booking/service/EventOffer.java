package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.PublicEventResult;
import com.ticketon.application.inventory.query.ZoneRemainingSeats;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.OperatingHours;
import com.ticketon.domain.event.SalesPause;
import com.ticketon.domain.event.SalesPauseReason;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionPerformers;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.inventory.RemainingSeats;
import com.ticketon.domain.inventory.RemainingSeatsBadge;
import com.ticketon.domain.pricing.BundleProduct;
import com.ticketon.domain.pricing.EarlyBird;
import com.ticketon.domain.pricing.EarlyBirdStatus;
import com.ticketon.domain.pricing.EarlyBirds;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.SessionZone;
import com.ticketon.domain.pricing.TicketProduct;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 지금 이 행사가 파는 것 — 회차 · 구역마다의 가격과 잔여, 묶음권의 시작 가격.
 * <p>
 * 끝났거나 취소된 행사는 회차만 남기고 가격 · 잔여 · 묶음권을 비운다. 고를 것이 없다(docs/04 "끝난 행사의 공개 페이지"). 예매를 열기 전에는 가격은
 * 보이고 잔여는 비운다.
 */
final class EventOffer {

    private final Event event;
    private final EventSchedule schedule;
    private final FloorPlan floorPlan;
    private final List<BundleProduct> bundleProducts;
    private final EarlyBirds earlyBirds;
    private final Map<Long, Map<Long, RemainingSeats>> remainingBySession;
    private final Instant now;
    private final EventStatus status;

    /** @param schedule 회차 방식을 아직 고르지 않은 작성 중 행사면 null */
    EventOffer(Event event, EventSchedule schedule, FloorPlan floorPlan, List<BundleProduct> bundleProducts, EarlyBirds earlyBirds,
            List<ZoneRemainingSeats> remaining, Instant now) {
        this.event = event;
        this.schedule = schedule;
        this.floorPlan = floorPlan;
        this.bundleProducts = bundleProducts;
        this.earlyBirds = earlyBirds;
        this.remainingBySession = remaining.stream().collect(Collectors.groupingBy(ZoneRemainingSeats::sessionId,
                Collectors.toMap(ZoneRemainingSeats::zoneId, ZoneRemainingSeats::seats)));
        this.now = now;
        this.status = schedule == null ? event.status() : event.statusAt(schedule, now);
    }

    Instant now() {
        return now;
    }

    EventStatus status() {
        return status;
    }

    /** 판매가 중단됐고 주최자가 까닭을 적었을 때만. */
    String pauseReason() {
        return status == EventStatus.SALES_PAUSED
                ? event.activeOrganizerPause().map(SalesPause::reason).map(SalesPauseReason::value).orElse(null) : null;
    }

    LocalDate endedOn() {
        return status.isFinished() && schedule != null ? schedule.lastSession().map(this::dateOf).orElse(null) : null;
    }

    SessionMode sessionMode() {
        return schedule == null ? null : schedule.mode();
    }

    OperatingHours defaultOperatingHours() {
        return schedule == null ? null : schedule.defaultOperatingHours().orElse(null);
    }

    List<PublicEventResult.Session> sessions() {
        if (schedule == null) {
            return List.of();
        }
        List<PublicEventResult.Session> sessions = new ArrayList<>();
        for (EventDate date : schedule.dates()) {
            for (EventSession session : date.sessions()) {
                sessions.add(session(date.date(), session));
            }
        }
        return sessions;
    }

    private PublicEventResult.Session session(LocalDate date, EventSession session) {
        SessionTimes times = schedule.timesOf(session);
        SessionStatus sessionStatus = status.isFinished() ? SessionStatus.ENDED : times.status(event.bookingSettings(), now);
        boolean offered = !session.isCancelled() && sessionStatus == SessionStatus.ON_SALE && !status.isSalesOver();
        Optional<RemainingSeats> remaining = offered && showsRemaining()
                ? Optional.of(RemainingSeats.sum(remainingOf(session).values())) : Optional.empty();
        return new PublicEventResult.Session(session.id().orElseThrow(), date, session.time().map(TimedSessionTime::startTime).orElse(null),
                session.time().flatMap(TimedSessionTime::end).orElse(null),
                schedule.mode() == SessionMode.ALL_DAY ? schedule.operatingHoursOn(date) : null,
                session.performers().map(SessionPerformers::value).orElse(null), sessionStatus, session.isCancelled(),
                remaining.map(RemainingSeats::remaining).orElse(null), remaining.map(RemainingSeats::badge).orElse(RemainingSeatsBadge.NONE),
                offered ? pricedZones().stream().flatMap(zone -> sessionZone(session, zone).stream()).toList() : List.of());
    }

    private Optional<PublicEventResult.SessionZone> sessionZone(EventSession session, Zone zone) {
        long zoneId = zone.id().orElseThrow();
        return regularPrice(session, zone).map(price -> new PublicEventResult.SessionZone(zoneId, price.won(),
                earlyBirds.currentPrice(zoneId, TicketProduct.singleSession(), price, now).won(),
                showsRemaining() ? remainingIn(session, zoneId).remaining() : null));
    }

    /** 구역마다의 가격 안내 — 취소되지 않은 회차의 가격 범위. */
    List<PublicEventResult.ZonePrice> zones() {
        if (status.isFinished() || schedule == null) {
            return List.of();
        }
        List<EventSession> sessions = schedule.sessions().stream().filter(session -> !session.isCancelled()).toList();
        List<PublicEventResult.ZonePrice> zones = new ArrayList<>();
        for (Zone zone : pricedZones()) {
            List<Money> prices = sessions.stream().flatMap(session -> regularPrice(session, zone).stream()).sorted().toList();
            if (prices.isEmpty()) {
                continue;
            }
            long zoneId = zone.id().orElseThrow();
            Optional<EarlyBird> earlyBird = openEarlyBird(zoneId);
            zones.add(new PublicEventResult.ZonePrice(zoneId, zone.kind(), zone.name().value(), zone.color().value(), prices.getFirst().won(),
                    prices.getLast().won(),
                    earlyBird.map(_ -> earlyBirds.currentPrice(zoneId, TicketProduct.singleSession(), prices.getFirst(), now).won()).orElse(null),
                    earlyBird.map(open -> open.urgency(now)).orElse(null)));
        }
        return zones;
    }

    /** 판매가 멈춘 묶음권(묶은 날짜나 구역이 지워짐)은 뺀다. */
    List<PublicEventResult.Bundle> bundles() {
        if (status.isSalesOver() || schedule == null) {
            return List.of();
        }
        Set<SessionZone> bookable = bookableZones();
        return bundleProducts.stream()
                .filter(product -> product.salesHalt(schedule, floorPlan).isEmpty())
                .map(product -> new PublicEventResult.Bundle(product.id().orElseThrow(), product.terms().name().value(),
                        schedule.dates().stream().filter(date -> product.terms().dateIds().contains(date.id().orElseThrow())).map(EventDate::date)
                                .toList(),
                        floorPlan.zones().stream().map(zone -> zone.id().orElseThrow()).filter(product.terms().zoneIds()::contains).toList(),
                        product.terms().discountRate().value(), product.startingPrice(schedule, floorPlan, bookable).map(Money::won).orElse(null)))
                .toList();
    }

    /** 지금 살 수 있는 회차와 구역 — 마감되거나 매진된 회차의 가격으로 시작 가격을 보이지 않는다(docs/05). */
    private Set<SessionZone> bookableZones() {
        return schedule.sessions().stream()
                .filter(session -> !session.isCancelled() && schedule.timesOf(session).status(event.bookingSettings(), now) == SessionStatus.ON_SALE)
                .flatMap(session -> remainingOf(session).entrySet().stream()
                        .filter(zone -> !zone.getValue().isSoldOut())
                        .map(zone -> new SessionZone(session.id().orElseThrow(), zone.getKey())))
                .collect(Collectors.toSet());
    }

    /** 자리가 있는 구역만 판다 — 좌석을 하나도 배정하지 않은 지정형 구역은 고를 수 없다. */
    private List<Zone> pricedZones() {
        return floorPlan.zones().stream()
                .filter(zone -> remainingBySession.values().stream().anyMatch(zones -> zones.containsKey(zone.id().orElseThrow())))
                .toList();
    }

    /** 작성 중 행사의 미리보기에서는 가격이 0원 이하가 되는 조합이 있을 수 있다 — 판매를 시작하기 전에 걸러진다. */
    private static Optional<Money> regularPrice(EventSession session, Zone zone) {
        return SessionPrice.isValid(zone.basePrice(), session.priceAdjustment())
                ? Optional.of(SessionPrice.of(zone.basePrice(), session.priceAdjustment()).amount()) : Optional.empty();
    }

    private Optional<EarlyBird> openEarlyBird(long zoneId) {
        return earlyBirds.all().stream()
                .filter(earlyBird -> earlyBird.status(now) == EarlyBirdStatus.OPEN && earlyBird.covers(zoneId, TicketProduct.singleSession()))
                .findFirst();
    }

    private boolean showsRemaining() {
        return status == EventStatus.ON_SALE || status == EventStatus.SALES_PAUSED;
    }

    private Map<Long, RemainingSeats> remainingOf(EventSession session) {
        return remainingBySession.getOrDefault(session.id().orElseThrow(), Map.of());
    }

    private RemainingSeats remainingIn(EventSession session, long zoneId) {
        return remainingOf(session).getOrDefault(zoneId, RemainingSeats.of(0, 0));
    }

    private LocalDate dateOf(EventSession session) {
        return schedule.dateOf(session.id().orElseThrow()).date();
    }
}
