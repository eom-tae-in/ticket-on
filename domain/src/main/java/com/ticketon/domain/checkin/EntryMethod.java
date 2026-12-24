package com.ticketon.domain.checkin;

/** 검표 수단(docs/14 "입장은 기록으로 쌓입니다"). 이름은 저장소에 남으므로 바꾸지 않는다. */
public enum EntryMethod {

    /** QR 스캔. */
    QR,

    /** 수동 검색으로 찾아 들여보냈다. */
    MANUAL_SEARCH
}
