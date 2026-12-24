package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "찾은 표 입장 처리 요청")
public record EnterFoundTicketRequest(
        @Schema(description = "수동 검색이 준 티켓 id", example = "2207", requiredMode = REQUIRED)
        @NotNull(message = "입장할 표를 골라 주세요.")
        Long ticketId,

        @Schema(description = "[그래도 입장 처리]를 눌렀는지", requiredMode = REQUIRED)
        @NotNull(message = "입장 처리 방법을 알려 주세요.")
        Boolean force) {
}
