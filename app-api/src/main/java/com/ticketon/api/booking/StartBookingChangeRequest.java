package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.StartBookingChangeCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.HashSet;
import java.util.List;

/**
 * 변경할 자리 고르기 시작.
 *
 * @param ticketIds 바꿀 티켓
 * @param sessionId 옮길 회차
 */
@Schema(description = "변경할 자리 고르기 시작")
public record StartBookingChangeRequest(
        @ArraySchema(arraySchema = @Schema(description = "바꿀 티켓 id — 고른 차례대로 새 자리와 짝을 짓는다", requiredMode = REQUIRED))
        @NotEmpty(message = "바꿀 티켓을 골라 주세요.")
        List<@NotNull(message = "형식이 올바르지 않습니다.") @Positive(message = "형식이 올바르지 않습니다.") Long> ticketIds,

        @Schema(description = "옮길 회차 id. 좌석만 바꾸면 지금 회차", example = "12", requiredMode = REQUIRED)
        @NotNull(message = "회차를 골라 주세요.")
        @Positive(message = "형식이 올바르지 않습니다.")
        Long sessionId) {

    @Schema(hidden = true)
    @AssertTrue(message = "같은 티켓을 두 번 고를 수 없습니다.")
    public boolean isTicketsDistinct() {
        return ticketIds == null || new HashSet<>(ticketIds).size() == ticketIds.size();
    }

    StartBookingChangeCommand toCommand(AccountRef account, long bookingId) {
        return new StartBookingChangeCommand(account, bookingId, ticketIds, sessionId);
    }
}
