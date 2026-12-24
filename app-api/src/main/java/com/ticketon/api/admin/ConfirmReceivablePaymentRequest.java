package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/**
 * 미수금 납부 확인.
 *
 * @param paidOn 입금일
 */
@Schema(description = "미수금 납부 확인")
public record ConfirmReceivablePaymentRequest(
        @Schema(description = "입금일. 미수금이 생긴 날부터 오늘까지", example = "2026-12-05", requiredMode = REQUIRED)
        @NotNull(message = "입금일을 입력해 주세요.")
        LocalDate paidOn) {
}
