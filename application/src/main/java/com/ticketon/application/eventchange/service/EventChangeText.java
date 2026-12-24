package com.ticketon.application.eventchange.service;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.eventchange.SessionMove;
import com.ticketon.domain.eventchange.SessionMoves;
import com.ticketon.domain.eventchange.VenueMove;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** 행사 변경 · 취소의 알림과 기록에 함께 쓰는 글. */
final class EventChangeText {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy년 M월 d일(E)", Locale.KOREAN);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("M월 d일(E)", Locale.KOREAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private EventChangeText() {
    }

    /** "2027년 5월 8일(토) 19:00". 종일형은 날짜만 쓴다. */
    static String dateOf(EventSchedule schedule, long sessionId) {
        return DATE.format(schedule.dateOf(sessionId).date()) + startTimeOf(schedule, sessionId);
    }

    /** "5월 8일(토) 19:00" — 제목과 기록에 쓴다. */
    static String shortDateOf(EventSchedule schedule, long sessionId) {
        return SHORT_DATE.format(schedule.dateOf(sessionId).date()) + startTimeOf(schedule, sessionId);
    }

    /** 날짜 순으로 쉼표로 잇는다. */
    static String datesOf(EventSchedule schedule, Collection<Long> sessionIds) {
        return sessionIds.stream().sorted(Comparator.comparing(id -> schedule.timesOf(schedule.session(id)).startsAt()))
                .map(id -> dateOf(schedule, id)).collect(Collectors.joining(", "));
    }

    /** 무엇을 취소했는지 한 줄 — "행사 취소", "5월 8일(토) 19:00 회차 취소", "5월 8일(토) 19:00 공연 중단". */
    static String cancellationOf(EventSchedule schedule, TicketCancellationReason reason, Set<Long> sessionIds) {
        return switch (reason) {
            case EVENT_CANCELLED -> "행사 취소";
            case PERFORMANCE_STOPPED -> shortDateOf(schedule, sessionIds.iterator().next()) + " 공연 중단";
            case SESSION_CANCELLED -> shortDateOf(schedule, sessionIds.iterator().next()) + " 회차 취소";
            default -> throw new IllegalArgumentException("회차 단위 취소가 아닙니다: " + reason);
        };
    }

    static LocalDate dayOf(EventSchedule schedule, long sessionId) {
        return schedule.dateOf(sessionId).date();
    }

    /** 종일형이면 null. */
    static LocalTime startOf(EventSchedule schedule, long sessionId) {
        return schedule.session(sessionId).time().map(time -> time.startTime()).orElse(null);
    }

    static String won(Money amount) {
        return "%,d원".formatted(amount.won());
    }

    /** "2027년 5월 8일(토) 19:00~21:00". 종료 시각이 없으면 시작만, 종일형은 그날의 운영 시간이다. */
    static String timesOf(SessionTimes times) {
        return DATE.format(times.date()) + " " + TIME.format(KoreanTime.toDateTime(times.startsAt()))
                + times.endsAt().map(end -> "~" + TIME.format(KoreanTime.toDateTime(end))).orElse("");
    }

    /** "연기 5월 8일(토) 19:00 → 5월 15일(토) 19:00", "장소 변경 소극장 늘봄 → 소극장 물결". 조작 기록에 쓴다. */
    static String changeOf(VenueMove venueMove, SessionMoves moves) {
        String times = moves.values().stream().map(move -> shortOf(move.before()) + " → " + shortOf(move.after())).collect(Collectors.joining(", "));
        if (venueMove == null) {
            return "연기 " + times;
        }
        String venue = "장소 변경 %s → %s".formatted(venueMove.before().name(), venueMove.after().name());
        return moves.isEmpty() ? venue : venue + " (일시 " + times + ")";
    }

    private static String shortOf(SessionMove.DateAndTime time) {
        return SHORT_DATE.format(time.date()) + (time.startTime() == null ? "" : " " + TIME.format(time.startTime()));
    }

    private static String startTimeOf(EventSchedule schedule, long sessionId) {
        LocalTime start = startOf(schedule, sessionId);
        return start == null ? "" : " " + TIME.format(start);
    }
}
