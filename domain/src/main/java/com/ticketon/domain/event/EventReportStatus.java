package com.ticketon.domain.event;

/**
 * 신고의 상태. 닫힌 상태의 이름표는 신고자에게 보내는 결과 한 줄이다(docs/01 "신고") — 무엇을 조치했는지는 알리지 않는다.
 * <p>
 * 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum EventReportStatus {

    /** 관리자의 확인을 기다린다. */
    RECEIVED("접수"),

    ACTION_TAKEN("조치했습니다"),

    NO_PROBLEM_FOUND("문제를 찾지 못했습니다");

    private final String label;

    EventReportStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isClosed() {
        return this != RECEIVED;
    }
}
