package com.ticketon.domain.booking;

/** 대신 취소 문의의 상태. 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다. */
public enum CancellationInquiryStatus {

    /** 관리자가 확인하기를 기다린다. */
    WAITING,

    /** 대신 취소했다. */
    CANCELLED,

    /** 오류가 없었던 것으로 확인했다. */
    REJECTED
}
