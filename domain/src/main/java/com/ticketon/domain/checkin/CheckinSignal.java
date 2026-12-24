package com.ticketon.domain.checkin;

/** 결과를 알리는 신호 — 화면 전체 색, 아이콘, 소리가 이것을 따른다(docs/10 "신호 — 화면이 기본, 소리는 보조"). */
public enum CheckinSignal {

    /** 통과. */
    PASS,

    /** 경고 — 사람이 보고 정하거나, 관객에게 할 일을 알려 준다. */
    WARNING,

    /** 차단. */
    BLOCK
}
