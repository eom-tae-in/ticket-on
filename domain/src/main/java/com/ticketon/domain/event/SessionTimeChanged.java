package com.ticketon.domain.event;

/**
 * 이미 있던 회차의 날짜 · 시작 · 종료 시각이 바뀌었다는 알림 — 일정을 저장한 뒤 유스케이스가 발행한다. 비어 있던 종료 시각을 처음 채운 것은 알리지
 * 않는다. 재고가 듣고, 티켓이 있거나 예매 중인 회차면 막는다 — 바뀐 일정도 함께 되돌아간다. 티켓이 있는 회차의 시간을 알림 · 공제 면제와 함께 바꾸는
 * 길은 회차 시간 변경(#105)이 연다.
 *
 * @param eventId   행사 id
 * @param sessionId 시간이 바뀐 회차의 id
 */
public record SessionTimeChanged(long eventId, long sessionId) {

    /**
     * @throws IllegalArgumentException id가 1보다 작으면
     */
    public SessionTimeChanged {
        if (eventId < 1 || sessionId < 1) {
            throw new IllegalArgumentException("행사 · 회차 id는 1 이상이어야 합니다: 행사 " + eventId + ", 회차 " + sessionId);
        }
    }
}
