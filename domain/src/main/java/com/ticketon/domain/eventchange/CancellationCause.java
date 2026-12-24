package com.ticketon.domain.eventchange;

/**
 * 주최자가 회차 · 행사를 취소하거나 공연을 멈춘 까닭 두 가지(docs/04 "회차 취소"). 환불은 어느 쪽이든 바로 나가고, <b>배상만 갈린다</b>.
 * <p>
 * 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum CancellationCause {

    /** 주최자 사정 — 입장료의 10%를 바로 배상한다. */
    ORGANIZER_CIRCUMSTANCES("주최자 사정"),

    /** 불가항력 — 천재지변, 정부의 공연 금지. 배상은 관리자가 확인할 때까지 보류한다. 주최자가 고르게만 하면 모든 취소가 불가항력이 된다. */
    FORCE_MAJEURE("불가항력");

    private final String label;

    CancellationCause(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 배상을 관리자 확인까지 보류하는지. */
    public boolean holdsCompensation() {
        return this == FORCE_MAJEURE;
    }
}
