package com.ticketon.api.inventory;

import static com.ticketon.api.inventory.StaffSeatController.INVALID_ID_MESSAGE;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.inventory.port.in.ChangeSeatExclusionCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 판매 제외 좌석 정하기 · 풀기 요청.
 *
 * @param seatIds    고른 좌석 id
 * @param excluded   판매 제외할지(true) 풀지(false)
 * @param sessionIds 고른 회차 id. 비우면 전 회차
 */
@Schema(description = "판매 제외 좌석 정하기 · 풀기")
public record ChangeSeatExclusionRequest(
        @ArraySchema(arraySchema = @Schema(description = "고른 좌석 id — 하나 이상. 같은 id를 두 번 보내도 한 번이다", requiredMode = REQUIRED),
                schema = @Schema(example = "10001"))
        @NotEmpty(message = "좌석을 골라 주세요.")
        List<@NotNull(message = INVALID_ID_MESSAGE) @Positive(message = INVALID_ID_MESSAGE) Long> seatIds,

        @Schema(description = "판매 제외할지(true) 풀지(false)", example = "true", requiredMode = REQUIRED)
        @NotNull(message = "판매 제외할지 골라 주세요.")
        Boolean excluded,

        @ArraySchema(arraySchema = @Schema(description = "고른 회차 id. 비우면 전 회차(끝났거나 취소된 회차는 뺀다)", requiredMode = NOT_REQUIRED,
                nullable = true), schema = @Schema(example = "101"))
        List<@NotNull(message = INVALID_ID_MESSAGE) @Positive(message = INVALID_ID_MESSAGE) Long> sessionIds) {

    ChangeSeatExclusionCommand toCommand(ActingStaff actingStaff, long eventId) {
        return new ChangeSeatExclusionCommand(actingStaff, eventId, new LinkedHashSet<>(seatIds), excluded, chosenSessions(sessionIds));
    }

    static Set<Long> chosenSessions(List<Long> sessionIds) {
        return sessionIds == null ? Set.of() : new LinkedHashSet<>(sessionIds);
    }
}
