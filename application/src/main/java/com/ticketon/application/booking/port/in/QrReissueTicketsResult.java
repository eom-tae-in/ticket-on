package com.ticketon.application.booking.port.in;

import java.util.List;

/**
 * 재발행을 고를 수 있는 한 예매 건의 티켓.
 *
 * @param bookingId     예매 건 id
 * @param bookingNumber 보이는 예매번호
 * @param eventTitle    행사 이름
 * @param tickets       티켓 — 순번 순서. 취소된 티켓도 들어 있다
 */
public record QrReissueTicketsResult(long bookingId, String bookingNumber, String eventTitle, List<ReissuableTicket> tickets) {

    /**
     * 티켓 하나.
     *
     * @param ticketId  티켓 id
     * @param label     "R석 4열 5번", "스탠딩A · 0091-2"
     * @param sessions  가리키는 회차
     * @param cancelled 취소됐는지 — QR이 이미 무효라 바꿀 것이 없다
     * @param ended     공연이 끝났는지 — QR을 더 보이지 않는다
     * @param requested 관리자를 기다리는 신청에 들었는지
     */
    public record ReissuableTicket(long ticketId, String label, List<TicketSessionResult> sessions, boolean cancelled, boolean ended,
            boolean requested) {
    }
}
