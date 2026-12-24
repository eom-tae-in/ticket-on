package com.ticketon.application.stats.service;

import com.ticketon.application.checkin.port.out.EntryStatisticsRepository;
import com.ticketon.application.checkin.query.SessionEntryCounts;
import com.ticketon.application.checkin.query.SessionEntryCounts.EntranceMinute;
import com.ticketon.application.event.port.out.EventEntranceRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.stats.port.in.EntryStatusResult;
import com.ticketon.application.stats.port.in.EntryStatusResult.EntranceCount;
import com.ticketon.application.stats.port.in.EntryStatusResult.Forced;
import com.ticketon.application.stats.port.in.EntryStatusResult.SessionStatus;
import com.ticketon.application.stats.port.in.EntryStatusResult.Ticketless;
import com.ticketon.application.stats.port.in.EntryStatusResult.TimelineBar;
import com.ticketon.application.stats.port.in.GetEntryStatusQuery;
import com.ticketon.application.stats.port.in.GetEntryStatusUseCase;
import com.ticketon.application.stats.port.in.GetTodayEntrancesUseCase;
import com.ticketon.application.stats.port.out.EntryStatusQueryPort;
import com.ticketon.application.stats.query.ForcedEntry;
import com.ticketon.application.stats.query.TicketsToEnter;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.checkin.CheckinHours;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.policy.ProposedPolicy;
import com.ticketon.domain.ticket.Ticket;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EntryStatusService implements GetEntryStatusUseCase, GetTodayEntrancesUseCase {

    private static final long INTERVAL_SECONDS = ProposedPolicy.ENTRY_TIMELINE_INTERVAL.toSeconds();

    private final ViewedEvents viewedEvents;
    private final EventScheduleRepository scheduleRepository;
    private final EventEntranceRepository entranceRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final TicketRepository ticketRepository;
    private final EntryStatisticsRepository entryStatisticsRepository;
    private final EntryStatusQueryPort entryStatusQueryPort;
    private final Clock clock;

    EntryStatusService(ViewedEvents viewedEvents, EventScheduleRepository scheduleRepository, EventEntranceRepository entranceRepository,
            FloorPlanRepository floorPlanRepository, TicketRepository ticketRepository, EntryStatisticsRepository entryStatisticsRepository,
            EntryStatusQueryPort entryStatusQueryPort, Clock clock) {
        this.viewedEvents = viewedEvents;
        this.scheduleRepository = scheduleRepository;
        this.entranceRepository = entranceRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.ticketRepository = ticketRepository;
        this.entryStatisticsRepository = entryStatisticsRepository;
        this.entryStatusQueryPort = entryStatusQueryPort;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public EntryStatusResult get(GetEntryStatusQuery query) {
        Event event = viewedEvents.find(query.actingStaff(), query.eventId());
        EventSchedule schedule = scheduleOf(query.eventId());
        List<EventSession> sessions = liveSessions(schedule);
        Instant now = clock.instant();
        Optional<EventSession> selected = query.sessionId() == null
                ? latestOpened(event, schedule, sessions, now)
                : Optional.of(sessions.stream().filter(session -> session.id().orElseThrow() == query.sessionId()).findFirst()
                        .orElseThrow(() -> new NotFoundException(EventErrorCode.SESSION_NOT_FOUND, "회차 " + query.sessionId())));
        return new EntryStatusResult(sessions.stream().map(session -> sessionOf(schedule, session)).toList(),
                selected.map(session -> statusOf(schedule, session)).orElse(null), now);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Integer> todayEntrances(ActingStaff actingStaff, long eventId) {
        viewedEvents.find(actingStaff, eventId);
        EventSchedule schedule = scheduleOf(eventId);
        return liveSessions(schedule).stream()
                .filter(session -> schedule.timesOf(session).date().equals(KoreanTime.toDate(clock.instant())))
                .flatMap(session -> entryStatisticsRepository.countsOf(session.id().orElseThrow()).minutes().stream())
                .collect(Collectors.groupingBy(EntranceMinute::entranceId, Collectors.summingInt(EntranceMinute::entered)));
    }

    private EventSchedule scheduleOf(long eventId) {
        return scheduleRepository.findByEventId(eventId).orElseGet(() -> EventSchedule.timed(eventId));
    }

    private static List<EventSession> liveSessions(EventSchedule schedule) {
        return schedule.sessions().stream()
                .filter(session -> !session.isCancelled())
                .sorted(Comparator.comparing(session -> schedule.timesOf(session).startsAt()))
                .toList();
    }

    /** 가장 최근에 검표가 열린 회차 — 공연이 끝난 밤에도 그날 숫자를 본다. */
    private static Optional<EventSession> latestOpened(Event event, EventSchedule schedule, List<EventSession> sessions, Instant now) {
        CheckinHours hours = new CheckinHours(event, schedule);
        return sessions.stream()
                .filter(session -> !now.isBefore(hours.opensAt(schedule.timesOf(session))))
                .reduce((earlier, later) -> later)
                .or(() -> sessions.stream().findFirst());
    }

    private static EntryStatusResult.Session sessionOf(EventSchedule schedule, EventSession session) {
        long sessionId = session.id().orElseThrow();
        return new EntryStatusResult.Session(sessionId, schedule.timesOf(session).date(),
                session.time().map(TimedSessionTime::startTime).orElse(null), schedule.dates().indexOf(schedule.dateOf(sessionId)) + 1);
    }

    private SessionStatus statusOf(EventSchedule schedule, EventSession session) {
        long sessionId = session.id().orElseThrow();
        SessionEntryCounts counts = entryStatisticsRepository.countsOf(sessionId);
        TicketsToEnter tickets = entryStatusQueryPort.ticketsToEnter(sessionId, schedule.timesOf(session).startsAt());
        Map<Long, String> entranceNames = entryStatusQueryPort.findEntranceNames(schedule.eventId());
        Integer rate = tickets.booked() == 0 ? null : Math.round(counts.bookedEntered() * 100f / tickets.booked());
        return new SessionStatus(sessionId, counts.entered(), tickets.booked(), counts.bookedEntered(), rate, tickets.invited(),
                counts.invitedEntered(), counts.ticketlessEntries(), counts.ticketlessHeadCount(), counts.forced(),
                entrancesOf(schedule.eventId(), counts, entranceNames), ProposedPolicy.ENTRY_TIMELINE_INTERVAL, timelineOf(counts),
                forcedEntriesOf(schedule.eventId(), sessionId, entranceNames),
                entryStatusQueryPort.findTicketlessEntries(sessionId).stream()
                        .map(entry -> new Ticketless(entry.enteredAt(), entranceNames.get(entry.entranceId()), entry.headCount(),
                                entry.reasonDetail() == null ? entry.reason().label() : entry.reason().label() + " · " + entry.reasonDetail(),
                                entry.staffNickname()))
                        .toList(),
                counts.recordsDeleted());
    }

    /** 지금 입구는 아무도 안 들어왔어도 보이고, 지운 입구는 들어온 사람이 있을 때만 보인다. */
    private List<EntranceCount> entrancesOf(long eventId, SessionEntryCounts counts, Map<Long, String> names) {
        Map<Long, Integer> entered = new TreeMap<>(counts.minutes().stream()
                .collect(Collectors.groupingBy(EntranceMinute::entranceId, Collectors.summingInt(EntranceMinute::entered))));
        entranceRepository.findByEventId(eventId).entrances().forEach(entrance -> entered.putIfAbsent(entrance.id().orElseThrow(), 0));
        return entered.entrySet().stream().map(entry -> new EntranceCount(entry.getKey(), names.get(entry.getKey()), entry.getValue())).toList();
    }

    /** 처음 들어온 때부터 마지막까지. 사이에 아무도 없던 칸도 0으로 채운다. */
    private static List<TimelineBar> timelineOf(SessionEntryCounts counts) {
        TreeMap<Long, Integer> bars = counts.minutes().stream()
                .filter(minute -> minute.entered() > 0)
                .collect(Collectors.groupingBy(minute -> Math.floorDiv(minute.minute().getEpochSecond(), INTERVAL_SECONDS), TreeMap::new,
                        Collectors.summingInt(EntranceMinute::entered)));
        List<TimelineBar> timeline = new ArrayList<>();
        if (!bars.isEmpty()) {
            for (long bar = bars.firstKey(); bar <= bars.lastKey(); bar++) {
                timeline.add(new TimelineBar(Instant.ofEpochSecond(bar * INTERVAL_SECONDS), bars.getOrDefault(bar, 0)));
            }
        }
        return timeline;
    }

    private List<Forced> forcedEntriesOf(long eventId, long sessionId, Map<Long, String> entranceNames) {
        List<ForcedEntry> entries = entryStatusQueryPort.findForcedEntries(sessionId);
        if (entries.isEmpty()) {
            return List.of();
        }
        FloorPlan floorPlan = floorPlanRepository.findByEventId(eventId);
        return entries.stream()
                .map(entry -> new Forced(entry.enteredAt(), entranceNames.get(entry.entranceId()),
                        labelOf(ticketRepository.findById(entry.ticketId()).orElseThrow(), floorPlan)))
                .toList();
    }

    private static String labelOf(Ticket ticket, FloorPlan floorPlan) {
        Optional<SeatLabel> seat = ticket.seatId().isPresent() ? Optional.of(floorPlan.labelOf(ticket.seatId().getAsLong())) : Optional.empty();
        return ticket.label(floorPlan.zone(ticket.zoneId()).name(), seat).value();
    }
}
