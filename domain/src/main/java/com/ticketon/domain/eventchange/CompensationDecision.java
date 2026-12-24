package com.ticketon.domain.eventchange;

/**
 * 취소 처리 하나의 배상이 어떻게 됐는지(docs/04 "불가항력이면 배상이 없습니다").
 * <p>
 * 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum CompensationDecision {

    /** 보류한 배상이 없다 — 주최자 사정이라 바로 배상했거나, 불가항력인데 배상할 결제가 없었다. */
    NOTHING_HELD,

    /** 관리자의 확인을 기다린다. 그동안 그 행사는 정산 완료를 할 수 없다(docs/11). */
    AWAITING,

    /** 불가항력을 인정해 배상을 면제했다. */
    EXEMPTED,

    /** 불가항력이 아니라고 보아 배상했다. */
    PAID
}
