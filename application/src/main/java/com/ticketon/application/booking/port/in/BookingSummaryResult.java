package com.ticketon.application.booking.port.in;

import java.util.List;

/**
 * 예매 완료 화면에 보일 것.
 *
 * @param bookingId         예매 건 id
 * @param bookingNumber     보이는 예매번호 — "...0091"
 * @param eventTitle        행사 이름
 * @param venueName         장소 이름
 * @param sessions          회차 — 날짜 순
 * @param ticketLabels      티켓 표기 — 순번 순
 * @param firstTicketId     첫 티켓 id — "티켓 보기"가 여는 티켓
 * @param paidAmount        결제한 금액(원)
 * @param bookerPhoneNumber 예매 확인 문자를 보낸 번호 — 가운데를 가림
 * @param refundedForError  자리를 확정하지 못해 전액 환불했는지
 */
public record BookingSummaryResult(long bookingId, String bookingNumber, String eventTitle, String venueName, List<TicketSessionResult> sessions,
        List<String> ticketLabels, long firstTicketId, long paidAmount, String bookerPhoneNumber, boolean refundedForError) {
}
