package com.ticketon.domain.pricing;

/**
 * 묶음권의 판매가 멈춘 까닭 — 주최자가 날짜나 구역을 다시 골라야 풀린다(docs/05 "묶은 날짜나 파는 구역이 지워지면"). 4단계 화면에 "판매 멈춤 · 포함
 * 날짜가 지워졌습니다"처럼 보인다.
 */
public enum BundleSalesHalt {

    /** 묶은 날짜가 일정에서 지워졌다. */
    INCLUDED_DATE_REMOVED("포함 날짜가 지워졌습니다"),

    /** 파는 구역이 하나도 남지 않았다. */
    ZONE_REMOVED("파는 구역이 지워졌습니다"),

    /** 묶은 날짜의 회차가 모두 취소됐다. */
    INCLUDED_DATE_CANCELLED("포함 날짜의 회차가 모두 취소됐습니다");

    private final String description;

    BundleSalesHalt(String description) {
        this.description = description;
    }

    /** 주최자에게 보이는 까닭. */
    public String description() {
        return description;
    }
}
