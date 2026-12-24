package com.ticketon.domain.booking;

/**
 * 선점의 상태. 만료는 예매 건이 아니라 선점의 일이다(docs/06 "예매 건의 결제 상태", docs/14 "선점").
 * <p>
 * 이 상수 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum SeatHoldStatus {

    /** 좌석 · 매수를 잡고 있다(아직 하나도 고르지 않았어도). */
    ACTIVE,

    /** 관객이 다른 회차를 새로 골라 풀렸다. */
    REPLACED,

    /** 시간이 끝나 풀렸다. */
    EXPIRED,

    /** 결제를 마쳤다 — 잡은 자리는 팔렸다. */
    COMPLETED
}
