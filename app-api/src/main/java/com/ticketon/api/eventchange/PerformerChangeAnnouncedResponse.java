package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.PerformerChangeAnnouncedResult;
import io.swagger.v3.oas.annotations.media.Schema;

/** 출연자 변경을 알린 결과({@link PerformerChangeAnnouncedResult}). */
@Schema(description = "출연자 변경을 알린 결과")
public record PerformerChangeAnnouncedResponse(
        @Schema(description = "알린 예매자 수(사람)", example = "47", requiredMode = REQUIRED)
        int bookers,
        @Schema(description = "그 회차의 유효한 예매 티켓 장수", example = "89", requiredMode = REQUIRED)
        int tickets,
        @Schema(description = "알린 초대권 수(건)", example = "2", requiredMode = REQUIRED)
        int invitations) {

    static PerformerChangeAnnouncedResponse from(PerformerChangeAnnouncedResult result) {
        return new PerformerChangeAnnouncedResponse(result.bookers(), result.tickets(), result.invitations());
    }
}
