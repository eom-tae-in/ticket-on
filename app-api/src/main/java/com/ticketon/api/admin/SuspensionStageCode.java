package com.ticketon.api.admin;

import com.ticketon.domain.organizer.SuspensionStage;

/** 정지 단계의 API 이름({@link SuspensionStage}). 안쪽 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. */
public enum SuspensionStageCode {

    /** 1. 신규 개설 차단. */
    NEW_EVENTS_BLOCKED(SuspensionStage.NEW_EVENTS_BLOCKED),

    /** 2. 판매 중단. */
    SALES_STOPPED(SuspensionStage.SALES_STOPPED),

    /** 3. 전원 환불. */
    FULL_REFUND(SuspensionStage.FULL_REFUND),

    /** 4. 영구 정지. */
    PERMANENT(SuspensionStage.PERMANENT);

    private final SuspensionStage stage;

    SuspensionStageCode(SuspensionStage stage) {
        this.stage = stage;
    }

    SuspensionStage toStage() {
        return stage;
    }

    static SuspensionStageCode from(SuspensionStage stage) {
        for (SuspensionStageCode code : values()) {
            if (code.stage == stage) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 정지 단계: " + stage);
    }
}
