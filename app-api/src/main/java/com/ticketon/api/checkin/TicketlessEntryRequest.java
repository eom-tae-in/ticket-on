package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.checkin.TicketlessEntryReason;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "티켓 없이 입장 처리 요청")
public record TicketlessEntryRequest(
        @Schema(description = "인원", example = "1", requiredMode = REQUIRED)
        @NotNull(message = "인원을 입력해 주세요.")
        Integer headCount,

        @Schema(description = "사유", requiredMode = REQUIRED)
        @NotNull(message = "사유를 골라 주세요.")
        TicketlessEntryReason reason,

        @Schema(description = "사유가 기타일 때 적은 글", example = "공연 관계자 확인", requiredMode = NOT_REQUIRED)
        String reasonDetail) {
}
