package com.ticketon.api.inventory;

import static com.ticketon.api.inventory.StaffSeatController.INVALID_ID_MESSAGE;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.inventory.port.in.ChangeStaffReservationCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

/**
 * 관계자 확보 수 정하기 요청.
 *
 * @param zoneId     수량형 구역 id
 * @param count      관계자 확보 수
 * @param sessionIds 고른 회차 id. 비우면 전 회차
 */
@Schema(description = "수량형 구역의 관계자 확보 수 정하기")
public record ChangeStaffReservationRequest(
        @Schema(description = "수량형 구역 id", example = "31", requiredMode = REQUIRED)
        @NotNull(message = "구역을 골라 주세요.")
        @Positive(message = INVALID_ID_MESSAGE)
        Long zoneId,

        @Schema(description = "관계자 확보 수 — 0이면 확보하지 않는다", example = "10", requiredMode = REQUIRED)
        @NotNull(message = "관계자 확보 수를 적어 주세요.")
        @PositiveOrZero(message = "관계자 확보 수는 0 이상이어야 합니다.")
        Integer count,

        @ArraySchema(arraySchema = @Schema(description = "고른 회차 id. 비우면 전 회차(끝났거나 취소된 회차는 뺀다)", requiredMode = NOT_REQUIRED,
                nullable = true), schema = @Schema(example = "101"))
        List<@NotNull(message = INVALID_ID_MESSAGE) @Positive(message = INVALID_ID_MESSAGE) Long> sessionIds) {

    ChangeStaffReservationCommand toCommand(ActingStaff actingStaff, long eventId) {
        return new ChangeStaffReservationCommand(actingStaff, eventId, zoneId, count, ChangeSeatExclusionRequest.chosenSessions(sessionIds));
    }
}
