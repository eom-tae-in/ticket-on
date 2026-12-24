package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.booking.BookingFormResponse.ConsentResponse;
import com.ticketon.api.booking.CancellationFormResponse.TicketRefundResponse;
import com.ticketon.application.booking.port.in.BookingChangeResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 변경 확정 화면.
 *
 * @param holdId             선점 id
 * @param bookingId          바꿀 티켓이 든 예매 건
 * @param eventTitle         행사 이름
 * @param secondsLeft        남은 시간(초)
 * @param tickets            바꾸는 티켓마다 하나
 * @param refundAmount       환불 합계(원)
 * @param paymentAmount      새로 결제할 합계(원)
 * @param returnedToAudience 돌려받을 차이(원)
 * @param additionalPayment  더 낼 차이(원)
 * @param consents           받아야 하는 확인
 */
@Schema(description = "변경 확정 화면 — 환불과 새 결제를 따로 보인다")
public record BookingChangeResponse(
        @Schema(description = "선점 id", example = "900", requiredMode = REQUIRED)
        long holdId,

        @Schema(description = "바꿀 티켓이 든 예매 건 id", example = "77", requiredMode = REQUIRED)
        long bookingId,

        @Schema(description = "행사 이름", example = "새벽의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "서버 기준 남은 시간(초)", example = "412", requiredMode = REQUIRED)
        long secondsLeft,

        @ArraySchema(arraySchema = @Schema(description = "바꾸는 티켓마다 하나", requiredMode = REQUIRED))
        List<ChangedTicketResponse> tickets,

        @Schema(description = "기존 티켓의 환불 합계(원)", example = "40000", requiredMode = REQUIRED)
        long refundAmount,

        @Schema(description = "새로 결제할 합계(원)", example = "50000", requiredMode = REQUIRED)
        long paymentAmount,

        @Schema(description = "환불이 더 크면 그 차이(원). 아니면 0", example = "0", requiredMode = REQUIRED)
        long returnedToAudience,

        @Schema(description = "결제가 더 크면 그 차이(원). 아니면 0", example = "10000", requiredMode = REQUIRED)
        long additionalPayment,

        @ArraySchema(arraySchema = @Schema(description = "받아야 하는 확인 — 보일 차례", requiredMode = REQUIRED))
        List<ConsentResponse> consents) {

    static BookingChangeResponse from(BookingChangeResult result) {
        return new BookingChangeResponse(result.holdId(), result.bookingId(), result.eventTitle(), result.secondsLeft(),
                result.tickets().stream().map(ChangedTicketResponse::from).toList(), result.refundAmount(), result.paymentAmount(),
                result.returnedToAudience(), result.additionalPayment(), result.consents().stream().map(ConsentResponse::from).toList());
    }

    /**
     * 티켓 한 장의 변경.
     *
     * @param currentLabel    지금 자리
     * @param currentSessions 지금 회차
     * @param refund          환불
     * @param newLabel        새 자리
     * @param newSessions     새 회차
     * @param regularPrice    새 자리의 정가(원)
     * @param discountKind    새 자리에 적용된 할인
     * @param price           새로 결제할 금액(원)
     */
    @Schema(description = "티켓 한 장의 변경")
    public record ChangedTicketResponse(
            @Schema(description = "지금 자리", example = "S석 2열 3번", requiredMode = REQUIRED)
            String currentLabel,

            @ArraySchema(arraySchema = @Schema(description = "지금 회차", requiredMode = REQUIRED))
            List<TicketSessionResponse> currentSessions,

            @Schema(description = "지금 자리의 환불 — 배상은 붙지 않는다", requiredMode = REQUIRED)
            TicketRefundResponse refund,

            @Schema(description = "새 자리", example = "R석 4열 5번", requiredMode = REQUIRED)
            String newLabel,

            @ArraySchema(arraySchema = @Schema(description = "새 회차", requiredMode = REQUIRED))
            List<TicketSessionResponse> newSessions,

            @Schema(description = "새 자리의 정가(원)", example = "50000", requiredMode = REQUIRED)
            long regularPrice,

            @Schema(description = "새 자리에 적용된 할인. 쓴 쿠폰은 따라온다", requiredMode = REQUIRED)
            DiscountKindCode discountKind,

            @Schema(description = "새로 결제할 금액(원)", example = "50000", requiredMode = REQUIRED)
            long price) {

        static ChangedTicketResponse from(BookingChangeResult.ChangedTicketResult ticket) {
            return new ChangedTicketResponse(ticket.currentLabel(), ticket.currentSessions().stream().map(TicketSessionResponse::from).toList(),
                    TicketRefundResponse.from(ticket.refund()), ticket.newLabel(),
                    ticket.newSessions().stream().map(TicketSessionResponse::from).toList(), ticket.regularPrice(),
                    DiscountKindCode.from(ticket.discountKind()), ticket.price());
        }
    }
}
