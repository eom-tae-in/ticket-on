package com.ticketon.api.admin;

import com.ticketon.domain.eventchange.CompensationDecision;

/** 보류한 배상을 어떻게 정했는지의 API 이름({@link CompensationDecision}). */
public enum CompensationDecisionCode {

    /** 관리자의 확인을 기다린다. */
    AWAITING,

    /** 불가항력을 인정해 면제했다. */
    EXEMPTED,

    /** 불가항력이 아니라고 보아 배상했다. */
    PAID;

    static CompensationDecisionCode from(CompensationDecision decision) {
        return switch (decision) {
            case AWAITING -> AWAITING;
            case EXEMPTED -> EXEMPTED;
            case PAID -> PAID;
            case NOTHING_HELD -> throw new IllegalArgumentException("확인할 배상이 없는 취소입니다");
        };
    }
}
