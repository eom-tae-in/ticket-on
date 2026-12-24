package com.ticketon.api.eventchange;

import com.ticketon.domain.eventchange.CancellationCause;

/** 취소 사유의 API 이름. */
public enum CancellationCauseCode {

    /** 주최자 사정 — 환불과 함께 10%를 배상한다. */
    ORGANIZER_CIRCUMSTANCES(CancellationCause.ORGANIZER_CIRCUMSTANCES),

    /** 불가항력 — 배상은 관리자가 확인한 뒤 정한다. */
    FORCE_MAJEURE(CancellationCause.FORCE_MAJEURE);

    private final CancellationCause cause;

    CancellationCauseCode(CancellationCause cause) {
        this.cause = cause;
    }

    CancellationCause toCause() {
        return cause;
    }
}
