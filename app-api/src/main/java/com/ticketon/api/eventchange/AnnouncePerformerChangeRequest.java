package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.SessionPerformersRule;
import com.ticketon.application.eventchange.port.in.AnnouncePerformerChangeCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.SessionPerformers;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 출연자 변경 알림 요청.
 *
 * @param description 바뀐 내용
 * @param performers  회차 출연 칸에 새로 적을 내용
 */
@Schema(description = "출연자 변경 알림")
public record AnnouncePerformerChangeRequest(
        @Schema(description = "바뀐 내용 — 관객에게 이대로 간다. 한 줄, 100자까지", example = "주연 김배우 → 이배우", requiredMode = REQUIRED)
        @NotNull(message = "바뀐 내용을 입력해 주세요.")
        @PerformerChangeDescriptionRule
        String description,
        @Schema(description = "회차 출연 칸에 새로 적을 내용 — 출연 칸이 있는 회차면 있어야 한다. 100자까지", example = "이배우 · 박배우",
                requiredMode = NOT_REQUIRED, nullable = true)
        @SessionPerformersRule
        String performers) {

    AnnouncePerformerChangeCommand toCommand(ActingStaff actingStaff, long eventId, long sessionId) {
        return new AnnouncePerformerChangeCommand(actingStaff, eventId, sessionId, description, SessionPerformers.fromInput(performers));
    }
}
