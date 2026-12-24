package com.ticketon.domain.event;

import java.util.HashSet;
import java.util.List;

/**
 * 행사의 도면에서 이미 있던 좌석이 바뀌었다는 알림 — 블록을 옮기거나 돌렸거나, 좌석의 구역 · 속성 · 활성 여부가 바뀌었다. 도면을 저장한 뒤 유스케이스가
 * 발행한다. 재고가 듣고, 티켓이 걸렸거나 예매 중인 좌석이 있으면 막는다(docs/04 "예매가 열린 뒤 수정 범위") — 바뀐 도면도 함께 되돌아간다.
 *
 * @param eventId 행사 id
 * @param seatIds 실제로 바뀐 좌석의 id
 */
public record SeatsChanged(long eventId, List<Long> seatIds) {

    /**
     * @throws IllegalArgumentException id가 1보다 작거나, 좌석이 없거나 겹치면
     */
    public SeatsChanged {
        seatIds = List.copyOf(seatIds);
        if (eventId < 1 || seatIds.isEmpty() || seatIds.stream().anyMatch(seatId -> seatId < 1)) {
            throw new IllegalArgumentException("행사와 바뀐 좌석이 있어야 합니다: 행사 " + eventId + ", 좌석 " + seatIds);
        }
        if (new HashSet<>(seatIds).size() != seatIds.size()) {
            throw new IllegalArgumentException("좌석 id가 겹칩니다: 행사 " + eventId);
        }
    }

    /** 블록이 통째로 옮겨지거나 돌아갔다 — 그 안의 모든 좌석이 바뀐 것이다. */
    public static SeatsChanged in(long eventId, SeatBlock block) {
        return new SeatsChanged(eventId, SeatBlockNotices.seatIdsOf(block));
    }
}
