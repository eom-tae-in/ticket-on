package com.ticketon.api.event;

import com.ticketon.domain.pricing.SalesStartRequirement;

/** 판매 시작 전에 갖춰야 하는 것의 API 이름 — 화면 타입에 쓰인다. 도메인 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. */
public enum SalesStartRequirementCode {

    /** 포스터 — 1단계. */
    POSTER(SalesStartRequirement.POSTER),

    /** 회차 1개 이상 — 2단계. */
    SESSION(SalesStartRequirement.SESSION),

    /** 예매를 받을 수 있는 회차 — 2단계. */
    BOOKABLE_SESSION(SalesStartRequirement.BOOKABLE_SESSION),

    /** 구역 1개 이상 — 3단계. */
    ZONE(SalesStartRequirement.ZONE),

    /** 지정형 구역의 좌석 — 3단계. */
    SEAT_IN_ZONE(SalesStartRequirement.SEAT_IN_ZONE),

    /** 1원 이상인 회차 가격 — 4단계. */
    SESSION_PRICE(SalesStartRequirement.SESSION_PRICE),

    /** 팔 수 있는 묶음권 — 4단계. */
    SELLABLE_BUNDLE_PRODUCT(SalesStartRequirement.SELLABLE_BUNDLE_PRODUCT),

    /** 예매 종료보다 앞선 오픈 시각 — 5단계. */
    OPEN_BEFORE_CLOSE(SalesStartRequirement.OPEN_BEFORE_CLOSE);

    private final SalesStartRequirement requirement;

    SalesStartRequirementCode(SalesStartRequirement requirement) {
        this.requirement = requirement;
    }

    static SalesStartRequirementCode from(SalesStartRequirement requirement) {
        for (SalesStartRequirementCode code : values()) {
            if (code.requirement == requirement) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 판매 시작 조건: " + requirement);
    }
}
