package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.eventchange.SessionMove;
import io.swagger.v3.oas.annotations.media.Schema;

/** 옮기는 회차 하나. */
@Schema(description = "옮기는 회차 하나")
public record SessionMoveResponse(
        @Schema(description = "회차 id", example = "12", requiredMode = REQUIRED)
        long sessionId,
        @Schema(description = "신청할 때의 일시", requiredMode = REQUIRED)
        SessionDateTimeResponse before,
        @Schema(description = "새 일시", requiredMode = REQUIRED)
        SessionDateTimeResponse after) {

    public static SessionMoveResponse from(SessionMove move) {
        return new SessionMoveResponse(move.sessionId(), SessionDateTimeResponse.from(move.before()), SessionDateTimeResponse.from(move.after()));
    }
}
