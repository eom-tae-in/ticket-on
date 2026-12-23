package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.event.port.in.ApplySeatingTemplateCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 좌석 템플릿으로 시작하기 요청.
 *
 * @param template      고른 템플릿
 * @param replaceBlocks 지금 배치를 지우는 것을 확인했는지
 */
@Schema(description = "좌석 템플릿으로 시작하기 (위저드 3단계)")
public record ApplySeatingTemplateRequest(
        @Schema(description = "고른 템플릿 — GET /api/organizer/seating-templates의 template", example = "SMALL_THEATER", requiredMode = REQUIRED)
        @NotNull(message = "좌석 템플릿을 골라 주세요.")
        SeatingTemplateCode template,

        @Schema(description = "이미 블록이 있을 때 지금 배치를 지우는 것을 확인했는지. 처음에는 false로 보내고, 409 SEATING_TEMPLATE_REPLACES_BLOCKS를 "
                + "받으면 확인을 받은 뒤 true로 다시 보낸다", example = "false", requiredMode = REQUIRED)
        @NotNull(message = "지금 배치를 지울지 골라 주세요.")
        Boolean replaceBlocks) {

    ApplySeatingTemplateCommand toCommand(ActingStaff actingStaff, long eventId) {
        return new ApplySeatingTemplateCommand(actingStaff, eventId, template.toSeatingTemplate(), replaceBlocks);
    }
}
