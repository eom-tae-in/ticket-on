package com.ticketon.domain.ticket;

/** QR 재발행 신청의 상태. 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다. */
public enum QrReissueStatus {

    /** 관리자를 기다린다. */
    REQUESTED,

    /** 관리자가 열쇠를 바꿨다. */
    REISSUED,

    /** 관리자가 사유를 적어 반려했다. QR은 그대로다. */
    REJECTED
}
