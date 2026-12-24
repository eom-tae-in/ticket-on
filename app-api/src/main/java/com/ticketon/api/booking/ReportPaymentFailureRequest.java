package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.ReportPaymentFailureCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 결제창 실패 — 결제창이 실패 주소에 붙여 준 값.
 *
 * @param bookingNumber 예매번호
 * @param code          실패 코드
 * @param message       실패 문구
 */
@Schema(description = "결제창 실패")
public record ReportPaymentFailureRequest(
        @Schema(description = "예매번호(orderId)", example = "482915060091", requiredMode = REQUIRED)
        @NotBlank(message = "결제 정보가 올바르지 않습니다.")
        String bookingNumber,

        @Schema(description = "실패 코드", example = "REJECT_CARD_COMPANY", requiredMode = REQUIRED)
        @NotBlank(message = "결제 정보가 올바르지 않습니다.")
        String code,

        @Schema(description = "실패 문구", example = "카드사에서 거절했습니다.", requiredMode = REQUIRED)
        @NotBlank(message = "결제 정보가 올바르지 않습니다.")
        String message) {

    ReportPaymentFailureCommand toCommand(AccountRef account) {
        return new ReportPaymentFailureCommand(account, bookingNumber, code, message);
    }
}
