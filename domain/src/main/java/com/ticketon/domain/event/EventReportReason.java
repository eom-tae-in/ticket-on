package com.ticketon.domain.event;

/**
 * 관객이 행사를 신고하는 사유(docs/01 "신고"). 공연 지연과 출연자 변경은 주최자가 처리하지 않은 경우라 관리자가 대신 처리한다.
 * <p>
 * 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum EventReportReason {

    FALSE_INFORMATION("허위 정보"),

    INAPPROPRIATE_CONTENT("부적절한 내용"),

    SUSPECTED_FRAUD("사기 의심"),

    PERFORMANCE_DELAY("공연 지연"),

    PERFORMER_CHANGE("출연자 변경");

    private final String label;

    EventReportReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
