package com.ticketon.domain.ticket;

import com.ticketon.domain.error.ErrorCode;

/**
 * 티켓 도메인의 오류 코드. 문구는 화면에 그대로 나간다.
 */
public enum TicketErrorCode implements ErrorCode {

    /**
     * 이미 취소된 티켓이다 — 다시 취소하거나, 취소된 티켓의 QR을 재발행하거나 날짜를 포기할 수 없다. 취소 버튼을 두 번 누르거나 다른 취소와 겹칠 때
     * 생긴다. 문구는 docs/99 E "오류 문구"에서 확정했다.
     */
    TICKET_ALREADY_CANCELLED("이미 취소된 티켓입니다."),

    /**
     * 묶음권에서 이미 포기한 날짜다 — 같은 날을 두 번 포기해 그날 몫을 두 번 받지 않는다. 포기 버튼을 두 번 누를 때 생긴다. 문구는 docs/99 E "오류 문구"에서 확정했다. 포기한 날에 QR을 찍을 때의 "환불받은 날짜입니다"(docs/07)는 검표(#90)의 문구다.
     */
    SESSION_ALREADY_FORFEITED("이미 포기한 날짜입니다."),

    /** 없는 티켓이거나 아무 티켓도 가리키지 않는 공유 링크다. */
    TICKET_NOT_FOUND("티켓을 찾을 수 없습니다."),

    /** 산 사람이 아닌 계정이 티켓을 열려 한다 — 받은 사람은 공유 링크로 본다. */
    TICKET_NOT_OWNED("예매하신 분만 볼 수 있는 티켓입니다."),

    /** 취소된 티켓에는 QR이 없다. */
    TICKET_QR_CANCELLED("취소된 티켓입니다."),

    /** 가리키는 회차가 모두 끝나 QR을 더 보이지 않는다. */
    TICKET_QR_ENDED("공연이 끝난 티켓입니다.");

    private final String message;

    TicketErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
