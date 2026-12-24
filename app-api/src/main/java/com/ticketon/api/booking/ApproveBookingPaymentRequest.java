package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.ApproveBookingPaymentCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 결제 승인 요청 — 결제창이 성공 주소에 붙여 준 값.
 *
 * @param paymentKey    결제 열쇠
 * @param bookingNumber 예매번호
 * @param amount        금액(원)
 */
@Schema(description = "결제 승인")
public record ApproveBookingPaymentRequest(
        @Schema(description = "결제 열쇠(paymentKey)", example = "tgen_20270301abcd", requiredMode = REQUIRED)
        @NotBlank(message = "결제 정보가 올바르지 않습니다.")
        @Size(max = 200, message = "결제 정보가 올바르지 않습니다.")
        String paymentKey,

        @Schema(description = "예매번호(orderId)", example = "482915060091", requiredMode = REQUIRED)
        @NotBlank(message = "결제 정보가 올바르지 않습니다.")
        String bookingNumber,

        @Schema(description = "인증한 금액(원)", example = "80000", requiredMode = REQUIRED)
        @NotNull(message = "결제 정보가 올바르지 않습니다.")
        @Positive(message = "결제 정보가 올바르지 않습니다.")
        Long amount) {

    ApproveBookingPaymentCommand toCommand(AccountRef account) {
        return new ApproveBookingPaymentCommand(account, paymentKey, bookingNumber, amount);
    }
}
