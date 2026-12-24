package com.ticketon.application.ticket.port.out;

import com.ticketon.application.ticket.query.TicketDestination;
import java.util.List;
import java.util.Map;

/**
 * 티켓이 가리키는 자리와 회차 조회 — 나가는 포트. <b>행사에서 지운 구역 · 좌석 · 회차도 읽는다.</b> 취소 · 회수된 티켓만 남은 자리는 지울 수 있고,
 * 티켓의 기록에는 원래 자리와 회차가 그대로 남는다(docs/09, docs/99 D "수정 제한의 기준").
 */
public interface TicketDestinationQueryPort {

    /** @return 티켓 id로 찾는 자리와 회차. 없는 티켓은 빠진다 */
    Map<Long, TicketDestination> findByTicketIds(List<Long> ticketIds);
}
