package com.ticketon.api.admin;

import com.ticketon.domain.eventchange.EventChangeRequestStatus;

/** 변경 신청 상태의 API 이름. */
public enum EventChangeRequestStatusCode {

    /** 승인을 기다린다. */
    REQUESTED,

    /** 승인했다. */
    APPROVED,

    /** 반려했다. */
    REJECTED,

    /** 주최자가 거뒀거나 그 회차가 취소됐다. */
    WITHDRAWN;

    static EventChangeRequestStatusCode from(EventChangeRequestStatus status) {
        return switch (status) {
            case REQUESTED -> REQUESTED;
            case APPROVED -> APPROVED;
            case REJECTED -> REJECTED;
            case WITHDRAWN -> WITHDRAWN;
        };
    }
}
