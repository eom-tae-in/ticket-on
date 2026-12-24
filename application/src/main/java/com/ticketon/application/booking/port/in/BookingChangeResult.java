package com.ticketon.application.booking.port.in;

import com.ticketon.application.booking.port.in.BookingFormResult.ConsentResult;
import com.ticketon.application.booking.port.in.CancellationFormResult.TicketRefundLine;
import com.ticketon.domain.pricing.DiscountKind;
import java.util.List;

/**
 * 변경 확정 화면.
 *
 * @param holdId             선점 id
 * @param bookingId          바꿀 티켓이 든 예매 건
 * @param eventTitle         행사 이름
 * @param secondsLeft        남은 시간(초)
 * @param tickets            바꾸는 티켓마다 하나
 * @param refundAmount       기존 티켓의 환불 합계(원)
 * @param paymentAmount      새로 결제할 합계(원)
 * @param returnedToAudience 환불이 더 크면 그 차이(원). 아니면 0
 * @param additionalPayment  결제가 더 크면 그 차이(원). 아니면 0
 * @param consents           받아야 하는 확인
 */
public record BookingChangeResult(long holdId, long bookingId, String eventTitle, long secondsLeft, List<ChangedTicketResult> tickets,
        long refundAmount, long paymentAmount, long returnedToAudience, long additionalPayment, List<ConsentResult> consents) {

    /**
     * 티켓 한 장의 변경.
     *
     * @param currentLabel    지금 자리
     * @param currentSessions 지금 회차
     * @param refund          지금 취소할 때와 같은 환불
     * @param newLabel        새 자리
     * @param newSessions     새 회차
     * @param regularPrice    새 자리의 정가(원)
     * @param discountKind    새 자리에 적용된 할인 — 쓴 쿠폰은 따라온다
     * @param price           새로 결제할 금액(원)
     */
    public record ChangedTicketResult(String currentLabel, List<TicketSessionResult> currentSessions, TicketRefundLine refund, String newLabel,
            List<TicketSessionResult> newSessions, long regularPrice, DiscountKind discountKind, long price) {
    }
}
