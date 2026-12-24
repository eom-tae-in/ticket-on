package com.ticketon.api.settlement;

import com.ticketon.application.settlement.port.in.EventSettlementResult;

/** 정산이 어디까지 왔는지의 API 이름({@link EventSettlementResult.State}). */
public enum SettlementStateCode {

    /** 행사가 아직 끝나지 않았다. */
    BEFORE_END,

    /** 정산 대기. */
    PENDING,

    /** 정산 완료. */
    COMPLETED;

    static SettlementStateCode from(EventSettlementResult.State state) {
        return switch (state) {
            case BEFORE_END -> BEFORE_END;
            case PENDING -> PENDING;
            case COMPLETED -> COMPLETED;
        };
    }
}
