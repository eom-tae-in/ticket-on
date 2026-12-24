package com.ticketon.application.stats.service;

import com.ticketon.application.checkin.port.out.EntryStatisticsRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.OpenAlertRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.inventory.port.out.RemainingSeatsQueryPort;
import com.ticketon.application.inventory.query.ZoneRemainingSeats;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.pricing.port.in.DiscountResult;
import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.application.pricing.port.out.EarlyBirdRepository;
import com.ticketon.application.stats.port.in.BookingStatusResult;
import com.ticketon.application.stats.port.in.BookingStatusResult.AgeGroups;
import com.ticketon.application.stats.port.in.BookingStatusResult.CouponUse;
import com.ticketon.application.stats.port.in.BookingStatusResult.EarlyBirdUse;
import com.ticketon.application.stats.port.in.BookingStatusResult.Seats;
import com.ticketon.application.stats.port.in.BookingStatusResult.Session;
import com.ticketon.application.stats.port.in.BookingStatusResult.Total;
import com.ticketon.application.stats.port.in.BookingStatusResult.Zone;
import com.ticketon.application.stats.port.in.GetBookingStatusUseCase;
import com.ticketon.application.stats.port.in.SessionSalesState;
import com.ticketon.application.stats.port.out.BookingStatusQueryPort;
import com.ticketon.application.stats.port.out.EntryStatusQueryPort;
import com.ticketon.application.stats.query.AgeGroupBookers;
import com.ticketon.application.stats.query.SalesAmount;
import com.ticketon.application.stats.query.TicketsToEnter;
import com.ticketon.application.stats.query.ZoneTickets;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.booking.BookerAgeGroup;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.SessionPerformers;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.inventory.RemainingSeats;
import com.ticketon.domain.policy.QuantityPolicy;
import com.ticketon.domain.pricing.Coupon;
import com.ticketon.domain.pricing.EarlyBird;
import com.ticketon.domain.pricing.EarlyBirdQuantity;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingStatusService implements GetBookingStatusUseCase {

    private static final Seats NO_SEATS = new Seats(0, 0, 0, 0, 0);
    private static final float PERCENT = 100f;

    private final ViewedEvents viewedEvents;
    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final RemainingSeatsQueryPort remainingSeatsQueryPort;
    private final EarlyBirdRepository earlyBirdRepository;
    private final CouponRepository couponRepository;
    private final EntryStatisticsRepository entryStatisticsRepository;
    private final EntryStatusQueryPort entryStatusQueryPort;
    private final BookingStatusQueryPort bookingStatusQueryPort;
    private final OpenAlertRepository openAlertRepository;
    private final Clock clock;

    BookingStatusService(ViewedEvents viewedEvents, EventScheduleRepository scheduleRepository, FloorPlanRepository floorPlanRepository,
            RemainingSeatsQueryPort remainingSeatsQueryPort, EarlyBirdRepository earlyBirdRepository, CouponRepository couponRepository,
            EntryStatisticsRepository entryStatisticsRepository, EntryStatusQueryPort entryStatusQueryPort,
            BookingStatusQueryPort bookingStatusQueryPort, OpenAlertRepository openAlertRepository, Clock clock) {
        this.viewedEvents = viewedEvents;
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.remainingSeatsQueryPort = remainingSeatsQueryPort;
        this.earlyBirdRepository = earlyBirdRepository;
        this.couponRepository = couponRepository;
        this.entryStatisticsRepository = entryStatisticsRepository;
        this.entryStatusQueryPort = entryStatusQueryPort;
        this.bookingStatusQueryPort = bookingStatusQueryPort;
        this.openAlertRepository = openAlertRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public BookingStatusResult get(ActingStaff actingStaff, long eventId) {
        Event event = viewedEvents.find(actingStaff, eventId);
        EventSchedule schedule = scheduleRepository.findByEventId(eventId).orElseGet(() -> EventSchedule.timed(eventId));
        FloorPlan floorPlan = floorPlanRepository.findByEventId(eventId);
        Instant now = clock.instant();
        List<ZoneTickets> tickets = bookingStatusQueryPort.countTickets(eventId, KoreanTime.startOfDay(KoreanTime.toDate(now)));
        List<AgeGroupBookers> bookers = bookingStatusQueryPort.countBookersByAgeGroup(eventId);
        List<Session> sessions = sessionsOf(event, schedule, floorPlan, tickets, bookers, now);
        return new BookingStatusResult(totalOf(sessions, tickets, bookingStatusQueryPort.salesAmountOf(eventId)), sessions,
                earlyBirdRepository.findByEventId(eventId).all().stream().map(earlyBird -> useOf(earlyBird, now)).toList(),
                couponRepository.findByEventId(eventId).stream().map(BookingStatusService::useOf).toList(),
                ageGroupsOf(bookers, null),
                event.statusAt(schedule, now) == EventStatus.AWAITING_OPEN ? openAlertRepository.countRequests(eventId) : null, now);
    }

    private List<Session> sessionsOf(Event event, EventSchedule schedule, FloorPlan floorPlan, List<ZoneTickets> tickets,
            List<AgeGroupBookers> bookers, Instant now) {
        EventStatus eventStatus = event.statusAt(schedule, now);
        List<Long> sessionIds = schedule.sessions().stream().map(session -> session.id().orElseThrow()).toList();
        Map<Long, List<ZoneRemainingSeats>> remaining = remainingSeatsQueryPort.remainingIn(sessionIds).stream()
                .collect(Collectors.groupingBy(ZoneRemainingSeats::sessionId));
        List<Session> sessions = new ArrayList<>();
        for (EventSession session : schedule.sessions().stream()
                .sorted(Comparator.comparing(session -> schedule.timesOf(session).startsAt())).toList()) {
            long sessionId = session.id().orElseThrow();
            SessionTimes times = schedule.timesOf(session);
            List<Zone> zones = session.isCancelled() ? List.of()
                    : zonesOf(floorPlan, remaining.getOrDefault(sessionId, List.of()),
                            tickets.stream().filter(zone -> zone.sessionId() == sessionId).toList());
            Seats seats = zones.stream().map(Zone::seats).reduce(NO_SEATS, Seats::plus);
            boolean doorsOpened = !session.isCancelled() && !now.isBefore(times.checkinOpensAt(event.bookingSettings()));
            TicketsToEnter toEnter = doorsOpened
                    ? entryStatusQueryPort.ticketsToEnter(sessionId, times.startsAt())
                    : new TicketsToEnter(0, 0);
            sessions.add(new Session(sessionId, times.date(), session.time().map(TimedSessionTime::startTime).orElse(null),
                    schedule.dates().indexOf(schedule.dateOf(sessionId)) + 1,
                    session.performers().map(SessionPerformers::value).orElse(null),
                    stateOf(event, eventStatus, session, times, seats, now), seats, zones,
                    doorsOpened ? entryStatisticsRepository.countsOf(sessionId).entered() : 0, toEnter.booked() + toEnter.invited(),
                    ageGroupsOf(bookers, sessionId)));
        }
        return sessions;
    }

    /** 좌석을 하나도 배정하지 않은 지정형 구역은 팔지 않아 없다. */
    private static List<Zone> zonesOf(FloorPlan floorPlan, List<ZoneRemainingSeats> remaining, List<ZoneTickets> tickets) {
        Map<Long, RemainingSeats> seats = remaining.stream()
                .collect(Collectors.toMap(ZoneRemainingSeats::zoneId, ZoneRemainingSeats::seats));
        Map<Long, ZoneTickets> sold = tickets.stream().collect(Collectors.toMap(ZoneTickets::zoneId, zone -> zone));
        return floorPlan.zones().stream()
                .filter(zone -> seats.containsKey(zone.id().orElseThrow()))
                .map(zone -> {
                    long zoneId = zone.id().orElseThrow();
                    RemainingSeats left = seats.get(zoneId);
                    ZoneTickets out = sold.getOrDefault(zoneId, new ZoneTickets(0, zoneId, 0, 0, 0));
                    return new Zone(zoneId, zone.name().value(), zone.color().value(),
                            new Seats(out.booked(), left.total() - left.withheld(), left.remaining(), out.invited(), left.withheld()));
                })
                .toList();
    }

    private static SessionSalesState stateOf(Event event, EventStatus eventStatus, EventSession session, SessionTimes times, Seats seats,
            Instant now) {
        if (session.isCancelled()) {
            return SessionSalesState.CANCELLED;
        }
        SessionSalesState byTime = switch (times.status(event.bookingSettings(), now)) {
            case ENDED -> SessionSalesState.ENDED;
            case SALES_CLOSED -> SessionSalesState.SALES_CLOSED;
            case ON_SALE -> SessionSalesState.ON_SALE;
        };
        if (byTime != SessionSalesState.ON_SALE) {
            return byTime;
        }
        return switch (eventStatus) {
            case DRAFT, AWAITING_OPEN -> SessionSalesState.BEFORE_OPEN;
            case ON_SALE -> seats.remaining() == 0 ? SessionSalesState.SOLD_OUT : SessionSalesState.ON_SALE;
            case SALES_PAUSED -> seats.remaining() == 0 ? SessionSalesState.SOLD_OUT : SessionSalesState.PAUSED;
            case SALES_CLOSED -> SessionSalesState.SALES_CLOSED;
            case ENDED, SETTLED, CANCELLED -> SessionSalesState.ENDED;
        };
    }

    private static Total totalOf(List<Session> sessions, List<ZoneTickets> tickets, SalesAmount amount) {
        List<Session> live = sessions.stream().filter(session -> session.state() != SessionSalesState.CANCELLED).toList();
        List<Zone> zones = live.stream().flatMap(session -> session.zones().stream())
                .collect(Collectors.toMap(Zone::zoneId, zone -> zone,
                        (one, other) -> new Zone(one.zoneId(), one.name(), one.color(), one.seats().plus(other.seats())),
                        LinkedHashMap::new))
                .values().stream().toList();
        return new Total(live.stream().map(Session::seats).reduce(NO_SEATS, Seats::plus),
                tickets.stream().mapToInt(ZoneTickets::bookedToday).sum(), zones, amount.net(), amount.refunded());
    }

    private static EarlyBirdUse useOf(EarlyBird earlyBird, Instant now) {
        return new EarlyBirdUse(earlyBird.id().orElseThrow(), DiscountResult.of(earlyBird.terms().discount()),
                earlyBird.terms().period().startsAt(), earlyBird.terms().period().endsAt(), earlyBird.status(now),
                earlyBird.terms().quantity().map(EarlyBirdQuantity::limit).orElse(null), earlyBird.claimedCount());
    }

    private static CouponUse useOf(Coupon coupon) {
        return new CouponUse(coupon.id().orElseThrow(), coupon.code().value(), DiscountResult.of(coupon.discount()),
                coupon.terms().usageLimit(), coupon.usedCount());
    }

    /** 예매자가 적으면 "50대 1명"만 보고도 누군지 짐작되므로 30명 이상일 때만 낸다(docs/11). */
    private static AgeGroups ageGroupsOf(List<AgeGroupBookers> bookers, Long sessionId) {
        List<AgeGroupBookers> counts = bookers.stream().filter(count -> Objects.equals(count.sessionId(), sessionId)).toList();
        int total = counts.stream().mapToInt(AgeGroupBookers::bookers).sum();
        if (total < QuantityPolicy.AGE_GROUP_STATS_MINIMUM_BOOKERS) {
            return null;
        }
        Map<BookerAgeGroup, Integer> percents = new EnumMap<>(BookerAgeGroup.class);
        for (BookerAgeGroup ageGroup : BookerAgeGroup.values()) {
            percents.put(ageGroup, 0);
        }
        counts.forEach(count -> percents.put(count.ageGroup(), Math.round(count.bookers() * PERCENT / total)));
        return new AgeGroups(total, percents);
    }
}
