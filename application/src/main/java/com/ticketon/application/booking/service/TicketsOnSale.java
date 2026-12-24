package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.TicketFaceResult;
import com.ticketon.application.booking.port.in.TicketSessionResult;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketDisplay;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 한 행사의 티켓을 화면에 보일 말로 바꾼다. 티켓에는 자리와 회차의 id만 있으므로 지금 행사를 따라가 읽는다 — 블록 이름의 오타를 고치면 산 티켓의 표기도
 * 바뀐다(docs/07 "티켓 표기").
 */
record TicketsOnSale(EventForSale sale) {

    private static final Comparator<TicketSessionResult> SESSION_ORDER = Comparator.comparing(TicketSessionResult::date)
            .thenComparing(TicketSessionResult::startTime, Comparator.nullsFirst(Comparator.naturalOrder()));

    ZoneName zoneNameOf(Ticket ticket) {
        return sale.floorPlan().zone(ticket.zoneId()).name();
    }

    /** 수량형이면 비어 있다. */
    Optional<SeatLabel> seatLabelOf(Ticket ticket) {
        return ticket.seatId().isPresent() ? Optional.of(sale.floorPlan().labelOf(ticket.seatId().getAsLong())) : Optional.empty();
    }

    /** "R석 4열 5번", "스탠딩A · 0091-2". */
    String labelOf(Ticket ticket) {
        return ticket.label(zoneNameOf(ticket), seatLabelOf(ticket)).value();
    }

    /** 가리키는 회차 — 날짜와 시각 순. */
    List<TicketSessionResult> sessionsOf(Ticket ticket) {
        return ticket.sessionIds().stream()
                .map(sessionId -> sessionOf(sessionId, ticket.isForfeited(sessionId)))
                .sorted(SESSION_ORDER)
                .toList();
    }

    /** 여러 티켓이 가리키는 회차를 겹치지 않게 — 포기 여부는 티켓마다 달라 넣지 않는다. */
    List<TicketSessionResult> sessionsOf(List<Ticket> tickets) {
        return tickets.stream().flatMap(ticket -> ticket.sessionIds().stream()).distinct()
                .map(sessionId -> sessionOf(sessionId, false))
                .sorted(SESSION_ORDER)
                .toList();
    }

    /** 티켓 화면. */
    TicketFaceResult faceOf(Ticket ticket) {
        return new TicketFaceResult(seatLabelOf(ticket).map(SeatLabel::value).orElseGet(() -> ticket.number().shortValue()),
                zoneNameOf(ticket).value(), BookingNoticeText.eventTitleOf(sale), sale.event().basicInformation().venue().name(), sessionsOf(ticket));
    }

    /** 입장 기록은 아직 없어(#92) 입장 완료는 나오지 않는다. */
    TicketDisplay displayOf(Ticket ticket, Instant now) {
        return ticket.display(timesOf(ticket), false, now);
    }

    boolean hasEnded(Ticket ticket, Instant now) {
        return ticket.hasAllSessionsEnded(timesOf(ticket), now);
    }

    LocalDate dateOf(long sessionId) {
        return sale.schedule().dateOf(sessionId).date();
    }

    /** 종일형이면 비어 있다. */
    Optional<LocalTime> startTimeOf(long sessionId) {
        return sale.schedule().session(sessionId).time().map(TimedSessionTime::startTime);
    }

    private TicketSessionResult sessionOf(long sessionId, boolean forfeited) {
        EventSession session = sale.schedule().session(sessionId);
        return new TicketSessionResult(dateOf(sessionId), startTimeOf(sessionId).orElse(null),
                session.time().map(TimedSessionTime::endTime).orElse(null), forfeited, session.isCancelled());
    }

    private Map<Long, SessionTimes> timesOf(Ticket ticket) {
        Map<Long, SessionTimes> times = new HashMap<>();
        ticket.sessionIds().forEach(sessionId -> times.put(sessionId, sale.schedule().timesOf(sale.schedule().session(sessionId))));
        return times;
    }
}
