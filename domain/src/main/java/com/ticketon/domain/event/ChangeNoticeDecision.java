package com.ticketon.domain.event;

/** "예매자에게 알릴까요?"에 주최자가 고른 답. 기본값은 없다(docs/04 "예매자에게 알리기"). */
public enum ChangeNoticeDecision {

    /** [알리기] */
    NOTIFY,

    /** [알리지 않음] */
    DO_NOT_NOTIFY
}
