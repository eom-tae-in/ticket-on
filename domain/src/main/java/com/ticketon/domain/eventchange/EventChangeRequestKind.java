package com.ticketon.domain.eventchange;

import com.ticketon.domain.ticket.DeductionExemptionCause;

/** 관리자의 승인을 받는 변경(docs/04 "회차 연기", "장소 변경"). */
public enum EventChangeRequestKind {

    /** 회차 하나를 다른 날짜로 옮긴다. */
    POSTPONEMENT("연기", DeductionExemptionCause.POSTPONEMENT),

    /** 행사의 장소를 바꾼다. 회차 일시를 함께 옮길 수 있다. */
    VENUE_CHANGE("장소 변경", DeductionExemptionCause.VENUE_CHANGE);

    private final String label;
    private final DeductionExemptionCause exemptionCause;

    EventChangeRequestKind(String label, DeductionExemptionCause exemptionCause) {
        this.label = label;
        this.exemptionCause = exemptionCause;
    }

    public String label() {
        return label;
    }

    /** 승인하면 이미 산 표에 붙는 공제 면제의 까닭. */
    public DeductionExemptionCause exemptionCause() {
        return exemptionCause;
    }
}
