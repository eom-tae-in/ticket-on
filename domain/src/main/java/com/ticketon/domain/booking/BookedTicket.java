package com.ticketon.domain.booking;

import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * 예매 건에 적은 티켓 한 장 — 어느 자리를 얼마에 사려는지. 결제창을 열기 전에 정해지고 바뀌지 않는다(docs/06 "결제창을 열기 전에 예매 건을 먼저
 * 만듭니다"). 승인되면 이대로 티켓이 발급된다.
 *
 * @param zoneId   구역
 * @param seatId   지정석이면 좌석. 수량형 · 묶음권이면 비어 있다
 * @param sessions 회차와 그 회차 가격 — 날짜 순. 묶음권이면 날짜마다 하나다
 * @param price    할인까지 정해진 가격
 */
public record BookedTicket(long zoneId, OptionalLong seatId, List<BookedSession> sessions, TicketPrice price) {

    public BookedTicket {
        Objects.requireNonNull(seatId, "seatId");
        sessions = List.copyOf(sessions);
        Objects.requireNonNull(price, "price");
        if (sessions.isEmpty()) {
            throw new IllegalArgumentException("티켓에는 회차가 하나 이상 있습니다");
        }
    }

    /**
     * 티켓이 가리키는 회차 하나.
     *
     * @param sessionId 회차
     * @param price     산 때의 그 회차 가격 — 묶음권에서 하루 몫을 돌려줄 때 근거가 된다
     */
    public record BookedSession(long sessionId, SessionPrice price) {

        public BookedSession {
            Objects.requireNonNull(price, "price");
        }
    }
}
