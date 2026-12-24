package com.ticketon.api.event;

import com.ticketon.domain.event.EventReportReason;

/** 신고 사유의 API 이름. 안쪽 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. */
public enum EventReportReasonCode {

    /** 허위 정보. */
    FALSE_INFORMATION(EventReportReason.FALSE_INFORMATION),

    /** 부적절한 내용. */
    INAPPROPRIATE_CONTENT(EventReportReason.INAPPROPRIATE_CONTENT),

    /** 사기 의심. */
    SUSPECTED_FRAUD(EventReportReason.SUSPECTED_FRAUD),

    /** 공연 지연. */
    PERFORMANCE_DELAY(EventReportReason.PERFORMANCE_DELAY),

    /** 출연자 변경. */
    PERFORMER_CHANGE(EventReportReason.PERFORMER_CHANGE);

    private final EventReportReason reason;

    EventReportReasonCode(EventReportReason reason) {
        this.reason = reason;
    }

    EventReportReason toReason() {
        return reason;
    }

    public static EventReportReasonCode from(EventReportReason reason) {
        for (EventReportReasonCode code : values()) {
            if (code.reason == reason) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 신고 사유: " + reason);
    }
}
