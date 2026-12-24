package com.ticketon.api.booking;

import com.ticketon.domain.ticket.ShareLinkInvalidReason;

/** 공유 링크가 무효가 된 까닭의 API 이름. */
public enum ShareLinkInvalidReasonCode {

    /** 취소되거나 변경됐다. */
    CANCELLED,

    /** 초대권이 회수됐다. */
    RECALLED,

    /** QR이 재발행됐다. */
    REISSUED,

    /** 행사가 끝났다. */
    EVENT_ENDED;

    static ShareLinkInvalidReasonCode from(ShareLinkInvalidReason reason) {
        return switch (reason) {
            case CANCELLED -> CANCELLED;
            case RECALLED -> RECALLED;
            case REISSUED -> REISSUED;
            case EVENT_ENDED -> EVENT_ENDED;
        };
    }
}
