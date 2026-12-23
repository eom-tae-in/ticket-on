package com.ticketon.api.booking;

import com.ticketon.application.booking.port.in.SeatSelectionResult.SeatChoiceState;

/** 관객에게 보이는 좌석 상태의 API 이름. 왜 고를 수 없는지는 알리지 않는다. */
public enum SeatChoiceStateCode {

    /** 빈자리 — 누를 수 있다. */
    AVAILABLE,

    /** 내가 고른 좌석. */
    MINE,

    /** 고를 수 없다 — 회색. */
    UNAVAILABLE;

    static SeatChoiceStateCode from(SeatChoiceState state) {
        return switch (state) {
            case AVAILABLE -> AVAILABLE;
            case MINE -> MINE;
            case UNAVAILABLE -> UNAVAILABLE;
        };
    }
}
