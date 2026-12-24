package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.PostponementFormResult;
import io.swagger.v3.oas.annotations.media.Schema;

/** 연기 신청 화면. */
@Schema(description = "연기 신청 화면")
public record PostponementFormResponse(
        @Schema(description = "지금 일시", requiredMode = REQUIRED)
        SessionDateTimeResponse current,
        @Schema(description = "함께 옮겨지는 예매 티켓 수", example = "48", requiredMode = REQUIRED)
        int bookingTickets,
        @Schema(description = "함께 옮겨지는 초대권 티켓 수", example = "2", requiredMode = REQUIRED)
        int invitationTickets,
        @Schema(description = "이 회차의 신청이 이미 승인을 기다리는지", requiredMode = REQUIRED)
        boolean alreadyPending) {

    static PostponementFormResponse from(PostponementFormResult result) {
        return new PostponementFormResponse(SessionDateTimeResponse.from(result.current()), result.bookingTickets(), result.invitationTickets(),
                result.alreadyPending());
    }
}
