package com.ticketon.application.booking.port.in;

import java.time.Instant;
import java.util.List;

/**
 * 관리자가 보는 예매 건.
 *
 * @param bookingNumber 보이는 예매번호 — "...0134"
 * @param bookedAt      결제한 시각
 * @param paidAmount    결제한 금액(원)
 * @param bundleName    묶음권 이름. 묶음권이 아니면 null
 */
public record BookingForAdminResult(long bookingId, String bookingNumber, long eventId, String eventTitle, long audienceAccountId, Instant bookedAt,
        long paidAmount, String bundleName, List<AdminTicket> tickets) {

    /**
     * 티켓 한 장.
     *
     * @param label              "R석 5열 2번"
     * @param paidAmount         이 티켓에 낸 금액(원)
     * @param cancellationReason 취소됐으면 그 사유 — "관객 취소". 아니면 null
     */
    public record AdminTicket(long ticketId, String label, List<TicketSessionResult> sessions, long paidAmount, String cancellationReason) {
    }
}
