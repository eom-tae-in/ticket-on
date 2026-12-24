package com.ticketon.application.booking.port.in;

import java.util.List;

/**
 * 산 사람이 보는 티켓.
 *
 * @param bookingId      예매 건 id
 * @param tickets        같은 예매 건에서 QR을 보일 수 있는 티켓 — 순번 순. 연 티켓이 반드시 들어 있다
 * @param transferNotice 양도 고지
 */
public record TicketQrResult(long bookingId, List<TicketQr> tickets, String transferNotice) {

    /**
     * QR 한 장.
     *
     * @param ticketId 티켓 id
     * @param qrKey    지금 QR 열쇠 — 공유 링크 주소도 이 값이다
     * @param face     티켓 화면
     */
    public record TicketQr(long ticketId, String qrKey, TicketFaceResult face) {

        /** 열쇠는 로그에 남기지 않는다. */
        @Override
        public String toString() {
            return "TicketQr[ticketId=" + ticketId + "]";
        }
    }
}
