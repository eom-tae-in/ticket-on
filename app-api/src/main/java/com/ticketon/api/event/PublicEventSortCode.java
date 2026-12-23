package com.ticketon.api.event;

import com.ticketon.application.event.query.PublicEventSort;

/** 공개 목록 정렬의 API 이름 — 공연일순 · 최신 등록순. */
public enum PublicEventSortCode {

    SESSION_DATE,
    NEWEST;

    PublicEventSort toSort() {
        return switch (this) {
            case SESSION_DATE -> PublicEventSort.SESSION_DATE;
            case NEWEST -> PublicEventSort.NEWEST;
        };
    }
}
