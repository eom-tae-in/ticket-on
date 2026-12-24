package com.ticketon.domain.organizer;

/**
 * 정지 4단계(docs/01 "정지 4단계"). 뒤 단계는 앞 단계의 효과를 모두 갖는다. 순서가 곧 무거운 순서다.
 * <p>
 * 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum SuspensionStage {

    /** 새 행사 만들기와 작성 중 행사의 판매 시작을 막는다. */
    NEW_EVENTS_BLOCKED("신규 개설 차단"),

    /** 관리자가 고른 행사의 판매를 멈춘다. */
    SALES_STOPPED("판매 중단"),

    /** 관리자가 고른 행사의 남은 회차를 취소하고 전원 환불한다. */
    FULL_REFUND("전원 환불"),

    /** 남은 회차를 모두 취소하고 주최자를 닫고 소유자를 차단한다. */
    PERMANENT("영구 정지");

    private final String label;

    SuspensionStage(String label) {
        this.label = label;
    }

    /** 1~4. */
    public int number() {
        return ordinal() + 1;
    }

    public String label() {
        return label;
    }
}
