package com.ticketon.api.eventchange;

import com.ticketon.domain.eventchange.EventChangeRequestKind;

/** 변경 신청 종류의 API 이름. */
public enum EventChangeRequestKindCode {

    /** 연기. */
    POSTPONEMENT,

    /** 장소 변경 — 일시를 함께 바꿀 수 있다. */
    VENUE_CHANGE;

    public static EventChangeRequestKindCode from(EventChangeRequestKind kind) {
        return switch (kind) {
            case POSTPONEMENT -> POSTPONEMENT;
            case VENUE_CHANGE -> VENUE_CHANGE;
        };
    }
}
