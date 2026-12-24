package com.ticketon.api.booking;

import com.ticketon.domain.ticket.TicketDisplayStatus;

/** 관객 화면의 티켓 상태의 API 이름. */
public enum TicketDisplayStatusCode {

    /** 유효. */
    VALID,

    /** 입장 완료. */
    ENTERED,

    /** 공연 종료. */
    PERFORMANCE_ENDED,

    /** 취소됨. */
    CANCELLED;

    public static TicketDisplayStatusCode from(TicketDisplayStatus status) {
        return switch (status) {
            case VALID -> VALID;
            case ENTERED -> ENTERED;
            case PERFORMANCE_ENDED -> PERFORMANCE_ENDED;
            case CANCELLED -> CANCELLED;
        };
    }
}
