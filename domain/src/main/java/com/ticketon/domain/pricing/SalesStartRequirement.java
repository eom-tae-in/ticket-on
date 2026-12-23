package com.ticketon.domain.pricing;

import com.ticketon.domain.event.EventWizardStep;

/**
 * 판매를 시작하려면 갖춰야 하는 것 — 빠지면 목록으로 보여 주고 그 단계로 바로 보낸다(docs/03 "판매 시작 직전에 검증합니다", docs/13). 순서는 위저드
 * 단계 순서다.
 * <p>
 * 제목 · 소개 · 장소 같은 1단계의 나머지 필수 항목, 구역의 기본가와 수량형의 정원은 저장할 때 이미 반드시 있어 여기 없다({@code
 * EventBasicInformation}, {@code ZoneSettings}). 5 · 6단계의 나머지는 처음 값이 있어 빠질 수 없다.
 */
public enum SalesStartRequirement {

    /** 포스터 — 1단계의 필수 항목이지만 행사를 만든 뒤 따로 올린다. */
    POSTER(EventWizardStep.BASIC_INFORMATION, "포스터를 올려 주세요."),

    /** 회차 1개 이상. */
    SESSION(EventWizardStep.SCHEDULE, "회차를 하나 이상 추가해 주세요."),

    /** 아직 예매를 받을 수 있는 회차 — 모두 지났으면 판매를 시작하자마자 판매 종료가 된다. */
    BOOKABLE_SESSION(EventWizardStep.SCHEDULE, "모든 회차의 예매 시간이 지났습니다. 날짜를 다시 확인해 주세요."),

    /** 구역 1개 이상. */
    ZONE(EventWizardStep.SEATING, "구역을 하나 이상 추가해 주세요."),

    /** 지정형 구역마다 팔 수 있는 좌석 — 없으면 관객에게 처음부터 매진으로 보인다. */
    SEAT_IN_ZONE(EventWizardStep.SEATING, "좌석이 없는 구역이 있습니다. 좌석을 배정하거나 구역을 지워 주세요."),

    /** 회차마다 1원 이상인 구역 가격. */
    SESSION_PRICE(EventWizardStep.PRICING, "0원 이하가 되는 회차 가격이 있습니다. 구역 가격이나 회차 가격 조정을 고쳐 주세요."),

    /** 팔 수 있는 묶음권 — 묶은 날짜나 파는 구역이 지워지면 팔 수 없다(docs/05 "묶은 날짜나 파는 구역이 지워지면"). */
    SELLABLE_BUNDLE_PRODUCT(EventWizardStep.PRICING, "팔 수 없게 된 묶음권이 있습니다. 날짜와 구역을 다시 고르거나 지워 주세요."),

    /** 예매 종료보다 앞선 오픈 시각. */
    OPEN_BEFORE_CLOSE(EventWizardStep.BOOKING_SETTINGS, "예매 오픈 시각이 마지막 회차의 예매 종료보다 늦습니다.");

    private final EventWizardStep step;
    private final String guidance;

    SalesStartRequirement(EventWizardStep step, String guidance) {
        this.step = step;
        this.guidance = guidance;
    }

    /** 고치러 갈 위저드 단계. */
    public EventWizardStep step() {
        return step;
    }

    /** 주최자에게 보여 줄 안내. */
    public String guidance() {
        return guidance;
    }
}
