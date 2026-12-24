package com.ticketon.domain.event;

import java.util.Map;

/**
 * 이미 있던 회차의 날짜 · 시작 · 종료 시각을 운영진이 바꿨다는 알림 — 일정을 저장한 뒤 유스케이스가 한 번 발행한다. 비어 있던 종료 시각을 처음 채운 것은
 * 알리지 않는다. 행사 변경이 듣고 이미 산 표에 공제 면제를 붙이고 알린다(docs/04 "예매가 열린 뒤 수정 범위"). 관리자가 승인한 연기 · 장소 변경은 까닭이
 * 달라 이것을 발행하지 않는다.
 *
 * @param eventId 행사 id
 * @param before  시간이 바뀐 회차마다 바뀌기 전의 날짜와 시각
 */
public record SessionTimesChanged(long eventId, Map<Long, SessionTimes> before) {

    /**
     * @throws IllegalArgumentException id가 1보다 작거나 바뀐 회차가 없으면
     */
    public SessionTimesChanged {
        before = Map.copyOf(before);
        if (eventId < 1 || before.isEmpty() || before.keySet().stream().anyMatch(sessionId -> sessionId < 1)) {
            throw new IllegalArgumentException("행사 · 회차 id는 1 이상이고 바뀐 회차가 있어야 합니다: 행사 " + eventId + ", 회차 " + before.keySet());
        }
    }
}
