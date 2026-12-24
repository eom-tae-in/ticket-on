package com.ticketon.domain.checkin;

import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.domain.ticket.Ticket;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 검표 화면에 보일 티켓 — "어디로 안내하나"만 크게 보인다(docs/10 "검표 화면"). 이름은 없다.
 *
 * @param headline 크게 — "1층 12열 7번", "스탠딩A · 0091-2", 묶음권은 "스탠딩A · 5/4 입장분"
 * @param detail   작게 — "R석 · 3/14 19:00", 묶음권은 "3일권 (5/3~5/5) · 2일차"
 */
public record CheckinTicketFace(String headline, String detail) {

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("M/d", Locale.KOREAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.KOREAN);
    private static final String SEPARATOR = " · ";

    public CheckinTicketFace {
        Objects.requireNonNull(headline, "headline");
        Objects.requireNonNull(detail, "detail");
    }

    /**
     * @param sessionId 들어가려는 회차 — 티켓이 가리키는 회차 중 하나
     * @param seatLabel 수량형이면 비어 있다
     */
    public static CheckinTicketFace of(Ticket ticket, EventSchedule schedule, long sessionId, ZoneName zoneName, Optional<SeatLabel> seatLabel) {
        LocalDate date = schedule.dateOf(sessionId).date();
        String when = SHORT_DATE.format(date) + schedule.session(sessionId).time().map(time -> " " + TIME.format(time.startTime())).orElse("");
        if (ticket.isBundle()) {
            List<LocalDate> dates = ticket.sessionIds().stream().map(id -> schedule.dateOf(id).date()).sorted().toList();
            return new CheckinTicketFace(zoneName.value() + SEPARATOR + SHORT_DATE.format(date) + slotOf(schedule.session(sessionId)) + " 입장분",
                    dates.size() + "일권 (" + rangeOf(dates) + ")" + SEPARATOR + (dates.indexOf(date) + 1) + "일차");
        }
        return seatLabel
                .map(seat -> new CheckinTicketFace(seat.value(), zoneName.value() + SEPARATOR + when))
                .orElseGet(() -> new CheckinTicketFace(ticket.label(zoneName, Optional.empty()).value(), when));
    }

    /** 이어지는 날이면 "5/3~5/5", 건너뛰면 "5/3, 5/5". */
    private static String rangeOf(List<LocalDate> dates) {
        boolean consecutive = dates.getFirst().plusDays(dates.size() - 1L).equals(dates.getLast());
        return consecutive
                ? SHORT_DATE.format(dates.getFirst()) + "~" + SHORT_DATE.format(dates.getLast())
                : dates.stream().map(SHORT_DATE::format).collect(Collectors.joining(", "));
    }

    /** 시간대를 나눈 행사면 " 14-16시", 정각이 아니면 " 14:30-16:00", 종료를 비웠으면 " 14:00". 종일형이면 없다. */
    private static String slotOf(EventSession session) {
        if (session.time().isEmpty()) {
            return "";
        }
        TimedSessionTime time = session.time().get();
        LocalTime start = time.startTime();
        return " " + time.end().map(end -> start.getMinute() == 0 && end.getMinute() == 0
                ? start.getHour() + "-" + end.getHour() + "시"
                : TIME.format(start) + "-" + TIME.format(end)).orElseGet(() -> TIME.format(start));
    }
}
