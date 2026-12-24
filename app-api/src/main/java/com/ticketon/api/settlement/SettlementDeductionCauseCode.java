package com.ticketon.api.settlement;

import com.ticketon.application.settlement.query.SettlementDeduction;

/** 배상 · 지연 환급이 나간 까닭의 API 이름({@link SettlementDeduction.Cause}). */
public enum SettlementDeductionCauseCode {

    /** 출연자가 바뀐 표를 관객이 취소하거나 그날을 포기했다. */
    PERFORMER_CHANGE,

    SESSION_CANCELLED,
    EVENT_CANCELLED,
    PERFORMANCE_STOPPED,

    /** 배상이 아니라 지연 환급이다. */
    PERFORMANCE_DELAY;

    static SettlementDeductionCauseCode from(SettlementDeduction.Cause cause) {
        return switch (cause) {
            case PERFORMER_CHANGE -> PERFORMER_CHANGE;
            case SESSION_CANCELLED -> SESSION_CANCELLED;
            case EVENT_CANCELLED -> EVENT_CANCELLED;
            case PERFORMANCE_STOPPED -> PERFORMANCE_STOPPED;
            case PERFORMANCE_DELAY -> PERFORMANCE_DELAY;
        };
    }
}
