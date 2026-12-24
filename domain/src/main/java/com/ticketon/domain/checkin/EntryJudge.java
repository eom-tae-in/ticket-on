package com.ticketon.domain.checkin;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * 스캔 판정(docs/14 "판단은 스캔하는 순간 일어납니다") — QR 열쇠, 행사, 취소, 회차, 검표 시작, 입장 기록의 차례로 본다. 먼저 걸린 까닭 하나만 알린다.
 * <p>
 * 어느 회차로 들어가는지는 스태프가 고르지 않는다. 티켓이 가리키는 회차 가운데 지금 검표가 열린 회차다. 열린 회차가 없으면 까닭을 말해 줄 회차를 오늘 것부터
 * 고른다 — 저녁 회차 표를 낮에 찍으면 "입장 가능: 18:00부터", 내일 표를 찍으면 "이 티켓은 5월 15일 입장분입니다".
 */
public final class EntryJudge {

    private final Event event;
    private final EventSchedule schedule;
    private final CheckinHours hours;

    public EntryJudge(Event event, EventSchedule schedule) {
        this.event = event;
        this.schedule = schedule;
        this.hours = new CheckinHours(event, schedule);
    }

    public EntryJudgement judge(ScannedQr scanned, Instant now) {
        return switch (scanned) {
            case ScannedQr.Unknown() -> EntryJudgement.unknownQr();
            case ScannedQr.Reissued() -> EntryJudgement.reissuedQr();
            case ScannedQr.Found found -> judgeTicket(found, now);
        };
    }

    private EntryJudgement judgeTicket(ScannedQr.Found found, Instant now) {
        Ticket ticket = found.ticket();
        if (found.eventId() != schedule.eventId()) {
            return EntryJudgement.wrongEvent();
        }
        if (ticket.cancellation().isPresent()) {
            return EntryJudgement.cancelledTicket(ticket.cancellation().get().reason());
        }
        EventSession session = sessionToEnter(ticket, now);
        SessionTimes times = schedule.timesOf(session);
        long sessionId = session.id().orElseThrow();
        if (session.isCancelled()) {
            return EntryJudgement.cancelledSession();
        }
        if (ticket.isForfeited(sessionId)) {
            return EntryJudgement.refundedDay();
        }
        if (!times.date().equals(KoreanTime.toDate(now))) {
            return EntryJudgement.wrongDate(usableDates(ticket));
        }
        if (now.isBefore(hours.opensAt(times))) {
            return EntryJudgement.notOpenYet(hours.opensAt(times));
        }
        if (!isOpen(times, now)) {
            return EntryJudgement.endedToday(session.time().map(TimedSessionTime::startTime));
        }
        List<PastEntry> entries = found.pastEntries().stream().filter(entry -> entry.sessionId() == sessionId).toList();
        if (entries.isEmpty() || event.bookingSettings().reentry().isAllowed()) {
            return EntryJudgement.admitted(sessionId, entries.size() + 1);
        }
        return EntryJudgement.alreadyEntered(sessionId, entries.getFirst());
    }

    /** 티켓이 가리키는 회차 중 지금 들어가려는 회차. 수동 검색이 찾은 표에도 같은 회차를 보인다. 순서는 쓸 수 있는 열린 회차, 열린 회차, 오늘 회차(곧 열릴 것 먼저), 다가오는 회차, 마지막 회차 순이다. */
    public EventSession sessionToEnter(Ticket ticket, Instant now) {
        List<EventSession> sessions = sessionsOf(ticket);
        Predicate<EventSession> open = session -> isOpen(schedule.timesOf(session), now);
        Predicate<EventSession> usable = session -> !session.isCancelled() && !ticket.isForfeited(session.id().orElseThrow());
        Predicate<EventSession> today = session -> schedule.timesOf(session).date().equals(KoreanTime.toDate(now));
        Predicate<EventSession> upcoming = session -> now.isBefore(schedule.timesOf(session).startsAt());
        return Stream.of(open.and(usable), open, today.and(upcoming), today, upcoming)
                .flatMap(condition -> sessions.stream().filter(condition).limit(1))
                .findFirst()
                .orElseGet(sessions::getLast);
    }

    private List<LocalDate> usableDates(Ticket ticket) {
        return sessionsOf(ticket).stream()
                .filter(session -> !session.isCancelled() && !ticket.isForfeited(session.id().orElseThrow()))
                .map(session -> schedule.timesOf(session).date())
                .distinct()
                .toList();
    }

    private List<EventSession> sessionsOf(Ticket ticket) {
        return ticket.sessionIds().stream()
                .map(schedule::session)
                .sorted(Comparator.comparing(session -> schedule.timesOf(session).startsAt()))
                .toList();
    }

    private boolean isOpen(SessionTimes times, Instant now) {
        return !now.isBefore(hours.opensAt(times)) && !now.isAfter(CheckinHours.closesAt(times));
    }
}
