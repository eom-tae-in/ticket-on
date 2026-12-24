package com.ticketon.application.ticket.query;

import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.event.ZoneName;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * 티켓이 가리키는 자리와 회차. 이름은 지금 행사의 것이다 — 블록 이름의 오타를 고치면 산 티켓의 표기도 바뀐다(docs/07 "티켓 표기").
 *
 * @param ticketId  티켓 id
 * @param zoneName  구역 이름
 * @param seatLabel 좌석 표기. 수량형이면 비어 있다
 * @param sessions  회차 — 날짜와 시각 순
 */
public record TicketDestination(long ticketId, ZoneName zoneName, Optional<SeatLabel> seatLabel, List<Session> sessions) {

    public TicketDestination {
        sessions = List.copyOf(sessions);
    }

    /**
     * 회차 하나.
     *
     * @param sessionId 회차 id
     * @param date      날짜
     * @param startTime 시작 시각. 종일형이면 null
     * @param endTime   끝나는 시각. 종일형이거나 정하지 않았으면 null
     * @param cancelled 주최자가 취소한 회차인지
     */
    public record Session(long sessionId, LocalDate date, LocalTime startTime, LocalTime endTime, boolean cancelled) {
    }
}
