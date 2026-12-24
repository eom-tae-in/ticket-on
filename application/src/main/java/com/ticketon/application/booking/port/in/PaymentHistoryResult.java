package com.ticketon.application.booking.port.in;

import com.ticketon.domain.payment.PaymentHistoryEntryKind;
import java.time.Instant;
import java.util.List;

/**
 * 결제 · 환불 내역.
 *
 * @param bookingNumber   보이는 예매번호 — "...0091"
 * @param eventTitle      행사 이름
 * @param entries         내역 줄 — 오래된 것부터
 * @param heldCompensation 관리자가 확인하고 있는 배상 합계(원). 없으면 0
 * @param discountSummary 적용된 할인 — "조기예매 2매", 없으면 "없음"
 * @param netPaidAmount   실 결제액(원)
 */
public record PaymentHistoryResult(String bookingNumber, String eventTitle, List<Entry> entries, long heldCompensation, String discountSummary,
        long netPaidAmount) {

    /**
     * 내역 한 줄.
     *
     * @param kind         종류
     * @param label        종류 문구 — "결제", "환불"
     * @param description  까닭 — "R석 4열 5번 · 3/15 19:30", "2매 취소"
     * @param amount       움직인 금액(원). 부호는 없다
     * @param returned     관객에게 돌아간 돈인지 — 빼기로 보인다
     * @param occurredAt   움직인 시각
     * @param ticketLabels 대상 티켓 표기
     */
    public record Entry(PaymentHistoryEntryKind kind, String label, String description, long amount, boolean returned, Instant occurredAt,
            List<String> ticketLabels) {
    }
}
