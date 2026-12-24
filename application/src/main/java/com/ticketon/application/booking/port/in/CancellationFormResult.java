package com.ticketon.application.booking.port.in;

import com.ticketon.domain.pricing.DiscountKind;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 예매 취소 화면.
 *
 * @param eventTitle 행사 이름
 * @param bookings   취소되지 않은 티켓이 있는 예매 건 — 먼저 예매한 차례
 */
public record CancellationFormResult(String eventTitle, List<BookingChoices> bookings) {

    /**
     * 예매 건 하나. 여러 건을 함께 취소해도 환불은 건별로 나간다.
     *
     * @param bookingId     예매 건 id
     * @param bookingNumber 보이는 예매번호 — "...0091"
     * @param bookedAt      예매한 시각
     * @param bundleName    묶음권 이름. 묶음권이 아니면 null
     * @param choices       고를 것
     */
    public record BookingChoices(long bookingId, String bookingNumber, Instant bookedAt, String bundleName, List<Choice> choices) {
    }

    /**
     * 고를 것 하나 — 지정석은 좌석 하나, 수량형은 같은 구역 · 같은 회차의 티켓 전부다. 수량형은 매수만 고르고 {@code tickets}의 앞에서부터 취소된다.
     *
     * @param ticketId       이것을 가리키는 티켓 id — 취소를 요청할 때 넘긴다
     * @param label          "R석 4열 5번", 수량형이면 구역 이름
     * @param byQuantity     매수로 고르는지
     * @param sessions       가리키는 회차
     * @param tickets        취소할 수 있는 티켓의 환불 — 금액이 높은 것부터. 취소할 수 없으면 비어 있다
     * @param refusalMessage 취소할 수 없는 까닭. 취소할 수 있으면 null
     * @param performerChanges 이 표를 산 뒤 알린 출연자 변경 — 알린 순서대로. 있으면 공제가 없고 10%를 배상한다
     */
    public record Choice(long ticketId, String label, boolean byQuantity, List<TicketSessionResult> sessions, List<TicketRefundLine> tickets,
            String refusalMessage, List<String> performerChanges) {
    }

    /**
     * 티켓 한 장을 지금 취소할 때의 환불.
     *
     * @param paidAmount            결제 금액(원)
     * @param alreadyRefundedAmount 이미 돌려받은 금액(원) — 묶음권 그날 몫 · 공연 지연 환급
     * @param discountKind          적용된 할인
     * @param viewingDate           공제율을 정한 관람일
     * @param daysBefore            그날까지 남은 날. 당일이 0
     * @param deductionRate         공제율(%)
     * @param deduction             공제액(원)
     * @param deductionExempt       주최자 사정으로 공제가 면제된 티켓인지
     * @param refundAmount          환불액(원). 배상은 들어 있지 않다
     * @param compensation          배상액(원)
     */
    public record TicketRefundLine(long paidAmount, long alreadyRefundedAmount, DiscountKind discountKind, LocalDate viewingDate,
            long daysBefore, int deductionRate, long deduction, boolean deductionExempt, long refundAmount, long compensation) {
    }
}
