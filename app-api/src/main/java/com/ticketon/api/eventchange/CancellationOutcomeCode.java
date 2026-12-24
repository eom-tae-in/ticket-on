package com.ticketon.api.eventchange;

import com.ticketon.domain.eventchange.CancellationOutcome;

/** 취소한 뒤 행사가 어떻게 되는지의 API 이름. */
public enum CancellationOutcomeCode {

    /** 남은 회차가 있어 행사는 그대로다. */
    SESSIONS_REMAIN(CancellationOutcome.SESSIONS_REMAIN),

    /** 행사 전체가 취소된다. */
    EVENT_CANCELLED(CancellationOutcome.EVENT_CANCELLED),

    /** 행사가 종료되고 공연한 회차는 정상 정산한다. */
    EVENT_ENDS(CancellationOutcome.EVENT_ENDS);

    private final CancellationOutcome outcome;

    CancellationOutcomeCode(CancellationOutcome outcome) {
        this.outcome = outcome;
    }

    static CancellationOutcomeCode from(CancellationOutcome outcome) {
        for (CancellationOutcomeCode code : values()) {
            if (code.outcome == outcome) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 결과: " + outcome);
    }
}
