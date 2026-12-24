package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.ForfeitBundleDayCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 묶음권 하루 포기.
 *
 * @param sessionId 포기할 날의 회차
 */
@Schema(description = "묶음권 하루 포기")
public record ForfeitBundleDayRequest(
        @Schema(description = "포기할 날의 회차 id", example = "12", requiredMode = REQUIRED)
        @NotNull(message = "포기할 날을 골라 주세요.")
        Long sessionId) {

    ForfeitBundleDayCommand toCommand(AccountRef account, long ticketId) {
        return new ForfeitBundleDayCommand(account, ticketId, sessionId);
    }
}
