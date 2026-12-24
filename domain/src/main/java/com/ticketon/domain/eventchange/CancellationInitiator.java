package com.ticketon.domain.eventchange;

/**
 * 누가 취소했는지 — 주최자 취소 이력에 남고 관리자만 본다(docs/04 "행사 취소"). 관객에게는 같은 "행사 취소"다.
 * <p>
 * 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum CancellationInitiator {

    /** 주최자가 스스로. */
    ORGANIZER,

    /** 관리자가 정지 3단계로. */
    ADMIN
}
