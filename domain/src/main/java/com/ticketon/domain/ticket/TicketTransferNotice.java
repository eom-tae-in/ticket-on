package com.ticketon.domain.ticket;

/** 티켓 양도 고지 — QR과 공유 링크를 보일 때 함께 보인다(docs/07 "티켓 양도는 만들지 않습니다"). */
public final class TicketTransferNotice {

    /** 고지 문구. */
    public static final String TEXT = "티켓 양도 기능은 제공하지 않습니다. QR을 공유할 경우 먼저 스캔한 사람이 입장하며, 이로 인한 문제는 책임지지 않습니다.";

    private TicketTransferNotice() {
    }
}
