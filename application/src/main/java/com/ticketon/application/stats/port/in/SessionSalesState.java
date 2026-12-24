package com.ticketon.application.stats.port.in;

/** 예매 현황의 회차에 보이는 상태 하나. 앞의 것이 맞으면 뒤는 보지 않는다. */
public enum SessionSalesState {

    /** 취소된 회차. */
    CANCELLED,

    /** 끝난 회차. */
    ENDED,

    /** 예매가 끝났고 회차는 아직 끝나지 않았다. */
    SALES_CLOSED,

    /** 예매를 아직 열지 않았다. */
    BEFORE_OPEN,

    SOLD_OUT,

    /** 행사의 판매가 멈춰 있다. */
    PAUSED,

    ON_SALE
}
