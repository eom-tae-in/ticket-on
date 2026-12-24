package com.ticketon.api.admin;

import com.ticketon.domain.ticket.QrReissueStatus;

/** QR 재발행 신청 상태의 API 이름. */
public enum QrReissueStatusCode {

    /** 처리를 기다린다. */
    REQUESTED,

    /** 재발행했다. */
    REISSUED,

    /** 반려했다. */
    REJECTED;

    static QrReissueStatusCode from(QrReissueStatus status) {
        return switch (status) {
            case REQUESTED -> REQUESTED;
            case REISSUED -> REISSUED;
            case REJECTED -> REJECTED;
        };
    }
}
