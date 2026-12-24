package com.ticketon.domain.checkin;

/** 티켓 없이 들여보낸 까닭(docs/10 "[티켓 없이 입장 처리]"). 이름은 저장소에 남으므로 바꾸지 않는다. */
public enum TicketlessEntryReason {

    PHONE_OFF("폰이 꺼짐"),
    NOT_FOUND("조회되지 않음"),

    /** 직접 적는다. */
    OTHER("기타");

    private final String label;

    TicketlessEntryReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
