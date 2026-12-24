package com.ticketon.application.admin.port.in;

import com.ticketon.application.booking.port.in.QrReissueTicketsResult.ReissuableTicket;
import com.ticketon.domain.ticket.QrReissueStatus;
import java.time.Instant;
import java.util.List;

/**
 * QR 재발행 처리 화면.
 *
 * @param requestId       신청 id
 * @param status          상태
 * @param bookingNumber   보이는 예매번호
 * @param eventTitle      행사 이름
 * @param reason          신청 사유 — 고른 사유, 기타면 직접 적은 글
 * @param requestedAt     신청한 시각
 * @param tickets         신청한 티켓
 * @param reviewedAt      처리한 시각. 기다리는 중이면 null
 * @param rejectionReason 반려 사유. 반려가 아니면 null
 */
public record QrReissueRequestResult(long requestId, QrReissueStatus status, String bookingNumber, String eventTitle, String reason,
        Instant requestedAt, List<RequestedTicket> tickets, Instant reviewedAt, String rejectionReason) {

    /**
     * 신청한 티켓 하나.
     *
     * @param ticket   티켓
     * @param reissued 열쇠를 바꿨는지
     */
    public record RequestedTicket(ReissuableTicket ticket, boolean reissued) {
    }
}
