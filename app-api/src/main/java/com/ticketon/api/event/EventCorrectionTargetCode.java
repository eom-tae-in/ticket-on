package com.ticketon.api.event;

import com.ticketon.domain.event.EventChangeHistoryTarget;

/** 행사에서 고치거나 고쳐 달라고 하는 칸의 API 이름. 안쪽 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. */
public enum EventCorrectionTargetCode {

    /** 제목. */
    TITLE(EventChangeHistoryTarget.TITLE),

    /** 소개. */
    INTRODUCTION(EventChangeHistoryTarget.INTRODUCTION),

    /** 포스터. */
    POSTER(EventChangeHistoryTarget.POSTER),

    /** 상세 안내. */
    VENUE_DETAILS(EventChangeHistoryTarget.VENUE_DETAILS),

    /** 지도 링크. */
    MAP_LINK(EventChangeHistoryTarget.MAP_LINK),

    /** 공개용 연락처. */
    PUBLIC_CONTACT(EventChangeHistoryTarget.PUBLIC_CONTACT),

    /** 출연. */
    SESSION_PERFORMERS(EventChangeHistoryTarget.SESSION_PERFORMERS);

    private final EventChangeHistoryTarget target;

    EventCorrectionTargetCode(EventChangeHistoryTarget target) {
        this.target = target;
    }

    public EventChangeHistoryTarget toTarget() {
        return target;
    }

    public static EventCorrectionTargetCode from(EventChangeHistoryTarget target) {
        for (EventCorrectionTargetCode code : values()) {
            if (code.target == target) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 칸: " + target);
    }
}
