package com.ticketon.api.invitation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.invitation.port.in.InvitationSessionResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;

/** 초대권이 가리키는 회차. */
@Schema(description = "초대권이 가리키는 회차")
public record InvitationSessionResponse(
        @Schema(description = "회차 id", example = "101", requiredMode = REQUIRED) long sessionId,
        @Schema(description = "날짜", example = "2027-03-15", requiredMode = REQUIRED) LocalDate date,
        @Schema(description = "시작 시각. 종일형이면 없다", example = "19:30", nullable = true) @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @Schema(description = "끝나는 시각. 종일형이거나 정하지 않았으면 없다", example = "21:30", nullable = true)
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        @Schema(description = "주최자가 취소한 회차인지", requiredMode = REQUIRED) boolean cancelled) {

    static InvitationSessionResponse from(InvitationSessionResult result) {
        return new InvitationSessionResponse(result.sessionId(), result.date(), result.startTime(), result.endTime(), result.cancelled());
    }
}
