package com.ticketon.domain.booking;

import java.util.HashSet;
import java.util.List;

/**
 * 변경으로 바꿀 티켓 — 한 예매 건에서 관객이 고른 순서대로다. 새로 고른 자리와 앞에서부터 한 장씩 짝을 지어 쿠폰과 공제 면제를 옮긴다(docs/99 E
 * "변경"). 결제가 끝날 때까지 이 티켓들은 그대로 유효하다(docs/08 "변경 중에는 기존 좌석을 유지합니다").
 *
 * @param bookingId 바꿀 티켓이 든 예매 건
 * @param ticketIds 바꿀 티켓, 하나 이상
 */
public record TicketReplacement(long bookingId, List<Long> ticketIds) {

    public TicketReplacement {
        ticketIds = List.copyOf(ticketIds);
        if (bookingId < 1) {
            throw new IllegalArgumentException("예매 건 id는 1 이상이어야 합니다: " + bookingId);
        }
        if (ticketIds.isEmpty() || new HashSet<>(ticketIds).size() != ticketIds.size()) {
            throw new IllegalArgumentException("바꿀 티켓은 겹치지 않게 하나 이상이어야 합니다: " + ticketIds);
        }
    }

    /** 바꿀 장수 — 새로 고를 장수와 같다. */
    public int count() {
        return ticketIds.size();
    }
}
