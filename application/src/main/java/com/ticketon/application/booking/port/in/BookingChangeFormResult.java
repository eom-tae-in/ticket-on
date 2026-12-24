package com.ticketon.application.booking.port.in;

import com.ticketon.application.booking.port.in.CancellationFormResult.TicketRefundLine;
import java.util.List;

/**
 * 예매 변경의 첫 화면.
 *
 * @param bookingId     예매 건 id
 * @param bookingNumber 보이는 예매번호
 * @param eventTitle    행사 이름
 * @param publicAddress 행사 공개 주소
 * @param tickets       취소되지 않은 티켓 — 순번 순서
 * @param sessions      지금 예매할 수 있는 회차 — 옮길 곳. 판매가 멈춘 행사면 비어 있다
 */
public record BookingChangeFormResult(long bookingId, String bookingNumber, String eventTitle, String publicAddress,
        List<ChangeableTicket> tickets, List<PublicEventResult.Session> sessions) {

    /**
     * 바꿀 수 있는 티켓 하나.
     *
     * @param ticketId       티켓 id
     * @param label          "R석 4열 5번", "스탠딩A · 0091-2"
     * @param sessions       가리키는 회차
     * @param refund         지금 바꾸면 돌려받는 돈. 바꿀 수 없으면 null
     * @param refusalMessage 바꿀 수 없는 까닭. 바꿀 수 있으면 null
     */
    public record ChangeableTicket(long ticketId, String label, List<TicketSessionResult> sessions, TicketRefundLine refund,
            String refusalMessage) {
    }
}
