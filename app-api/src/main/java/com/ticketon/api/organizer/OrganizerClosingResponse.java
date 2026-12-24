package com.ticketon.api.organizer;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.EventStatusCode;
import com.ticketon.application.settlement.port.in.OrganizerClosingResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 주최자를 닫을 수 있는지와, 못 닫게 하는 것. */
@Schema(description = "주최자 닫기 조건")
public record OrganizerClosingResponse(
        @Schema(description = "지금 닫을 수 있는지 — 정산이 끝나지 않은 행사도 미수금도 없다", requiredMode = REQUIRED)
        boolean closable,

        @Schema(description = "정산이 끝나지 않은 행사 — 작성 중인 행사는 세지 않는다. 없으면 빈 목록", requiredMode = REQUIRED)
        List<UnsettledOrganizerEvent> unsettledEvents,

        @Schema(description = "내지 않은 미수금(원). 없으면 0", example = "0", requiredMode = REQUIRED)
        long openReceivable) {

    static OrganizerClosingResponse from(OrganizerClosingResult result) {
        return new OrganizerClosingResponse(result.closable(), result.unsettledEvents().stream()
                .map(event -> new UnsettledOrganizerEvent(event.eventId(), event.title(), EventStatusCode.from(event.status())))
                .toList(), result.openReceivable().won());
    }

    @Schema(description = "정산이 끝나지 않은 행사 하나")
    public record UnsettledOrganizerEvent(
            @Schema(description = "행사 id", example = "31", requiredMode = REQUIRED)
            long eventId,

            @Schema(description = "행사명", example = "여름의 끝", requiredMode = REQUIRED)
            String title,

            @Schema(description = "행사 상태", requiredMode = REQUIRED)
            EventStatusCode status) {
    }
}
