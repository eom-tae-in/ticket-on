package com.ticketon.application.booking.service;

import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.ticket.Ticket;
import java.util.Map;

/**
 * 한 예매 건의 티켓마다 그 돈을 받은 결제. 처음부터 산 티켓은 예매 건의 결제이고, 변경으로 생긴 티켓은 변경의 새 결제다({@link Booking#replacement}). 환불은 돈을
 * 받은 결제로 돌려주고, 산 시각도 그 결제가 끝난 때다(docs/99 E "취소 · 환불").
 *
 * @param booking             예매 건
 * @param changeByNewTicketId 변경으로 생긴 티켓 id → 변경의 새 결제
 */
public record TicketPayments(Booking booking, Map<Long, Booking> changeByNewTicketId) {

    public TicketPayments {
        changeByNewTicketId = Map.copyOf(changeByNewTicketId);
    }

    public Booking paymentOf(Ticket ticket) {
        return changeByNewTicketId.getOrDefault(ticket.id().orElseThrow(), booking);
    }
}
