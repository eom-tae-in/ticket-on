package com.ticketon.domain.ticket;

/** 관객이 고르는 QR 재발행 사유(docs/07 "QR 재발행 — 신청"). */
public enum QrReissueReasonKind {

    LEAKED("티켓이 외부에 유출됨"),

    /** 주최자가 아니라 관리자가 처리하는 까닭이다 — 플랫폼 보안 문제다. */
    ACCOUNT_STOLEN("계정이 도용된 것 같음"),

    /** 직접 입력한다. */
    OTHER("기타");

    private final String label;

    QrReissueReasonKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
