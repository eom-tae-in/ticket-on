package com.ticketon.api.stats;

import com.ticketon.application.stats.port.in.SessionSalesState;

/** 예매 현황에 보이는 회차 상태의 API 이름. */
public enum SessionSalesStateCode {

    CANCELLED,
    ENDED,
    SALES_CLOSED,
    BEFORE_OPEN,
    SOLD_OUT,
    PAUSED,
    ON_SALE;

    static SessionSalesStateCode from(SessionSalesState state) {
        return switch (state) {
            case CANCELLED -> CANCELLED;
            case ENDED -> ENDED;
            case SALES_CLOSED -> SALES_CLOSED;
            case BEFORE_OPEN -> BEFORE_OPEN;
            case SOLD_OUT -> SOLD_OUT;
            case PAUSED -> PAUSED;
            case ON_SALE -> ON_SALE;
        };
    }
}
