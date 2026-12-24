package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.RequestBookingResult;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 결제창을 여는 데 쓸 값.
 *
 * @param bookingNumber 예매번호
 * @param amount        결제할 금액(원)
 * @param orderName     주문명
 * @param secondsLeft   남은 시간(초)
 */
@Schema(description = "결제창을 여는 데 쓸 값")
public record PaymentRequestResponse(
        @Schema(description = "예매번호 — 결제창의 주문 id로 넘긴다", example = "482915060091", requiredMode = REQUIRED)
        String bookingNumber,

        @Schema(description = "결제할 금액(원)", example = "80000", requiredMode = REQUIRED)
        long amount,

        @Schema(description = "주문명", example = "열두달 정기공연 2매", requiredMode = REQUIRED)
        String orderName,

        @Schema(description = "결제 시간이 끝날 때까지 남은 시간(초)", example = "420", requiredMode = REQUIRED)
        long secondsLeft) {

    static PaymentRequestResponse from(RequestBookingResult result) {
        return new PaymentRequestResponse(result.bookingNumber(), result.amount(), result.orderName(), result.secondsLeft());
    }
}
