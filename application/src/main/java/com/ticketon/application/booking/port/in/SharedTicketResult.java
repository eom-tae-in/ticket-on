package com.ticketon.application.booking.port.in;

import com.ticketon.domain.ticket.ShareLinkInvalidReason;

/** 공유 링크를 연 결과. */
public sealed interface SharedTicketResult {

    /**
     * 쓸 수 있는 링크.
     *
     * @param face           티켓 화면
     * @param transferNotice 양도 고지
     */
    record Usable(TicketFaceResult face, String transferNotice) implements SharedTicketResult {
    }

    /**
     * 무효가 된 링크 — 까닭만 알리고 티켓 정보는 주지 않는다.
     *
     * @param reason 까닭
     */
    record Invalid(ShareLinkInvalidReason reason) implements SharedTicketResult {
    }
}
