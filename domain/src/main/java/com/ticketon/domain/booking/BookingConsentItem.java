package com.ticketon.domain.booking;

/**
 * 예매할 때 받는 확인 넷(docs/01 "약관과 동의 — 예매 시"). 묶지 않고 하나씩 받는다 — 분쟁 때 "고지했다"는 근거다.
 * <p>
 * 이 상수 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum BookingConsentItem {

    /** 취소·환불 규정 확인 — 언제나 받는다. */
    CANCELLATION_POLICY,

    /** 연령 제한 확인 — 연령 제한이 있는 행사만. */
    AGE_RESTRICTION,

    /** 시야제한석 확인 — 시야제한석을 골랐을 때만. */
    RESTRICTED_VIEW_SEAT,

    /** 휠체어석 확인 — 휠체어석을 골랐을 때만. */
    WHEELCHAIR_SEAT
}
