package com.ticketon.application.event.query;

/** 공개 목록 카드의 배지. 정확한 잔여 숫자는 목록에 내보내지 않는다(docs/13 "잔여 좌석 표시"). */
public enum PublicEventBadge {

    /** 매진 임박 — 아직 예매할 수 있는 회차 중 하나라도 임박했다. */
    ALMOST_SOLD_OUT,

    /** 매진 — 아직 예매할 수 있는 회차가 모두 매진이다. */
    SOLD_OUT,

    /** 판매 일시 중단 — 목록에서 숨기지 않고 표시한다(docs/04 "판매 중단"). 잔여보다 먼저 알린다. */
    SALES_PAUSED
}
