package com.ticketon.domain.eventchange;

/** 회차를 취소한 뒤 행사가 어떻게 되는지 — 취소하기 전에 미리 알린다(docs/04 "남은 회차가 없어지면"). */
public enum CancellationOutcome {

    /** 시작하지 않은 회차가 남는다 — 행사는 그대로다. */
    SESSIONS_REMAIN,

    /** 공연한 회차 없이 모두 취소된다 — 행사가 취소됨이 된다. */
    EVENT_CANCELLED,

    /** 공연한 회차만 남는다 — 행사가 종료되고 그 회차는 정상 정산한다. */
    EVENT_ENDS
}
