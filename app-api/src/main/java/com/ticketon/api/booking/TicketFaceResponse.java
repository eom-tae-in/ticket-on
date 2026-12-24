package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.TicketFaceResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 티켓 화면.
 *
 * @param place      자리. 수량형이면 티켓 번호
 * @param zoneName   구역 이름
 * @param eventTitle 행사 이름
 * @param venueName  장소 이름
 * @param sessions   가리키는 회차
 */
@Schema(description = "티켓 화면")
public record TicketFaceResponse(
        @Schema(description = "자리. 수량형이면 티켓 번호", example = "1층 12열 7번", requiredMode = REQUIRED)
        String place,

        @Schema(description = "구역 이름", example = "R석", requiredMode = REQUIRED)
        String zoneName,

        @Schema(description = "행사 이름", example = "봄밤의 낭독극", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "장소 이름", example = "대학로 소극장 늘봄", requiredMode = REQUIRED)
        String venueName,

        @ArraySchema(arraySchema = @Schema(description = "가리키는 회차 — 날짜 순", requiredMode = REQUIRED))
        List<TicketSessionResponse> sessions) {

    static TicketFaceResponse from(TicketFaceResult result) {
        return new TicketFaceResponse(result.place(), result.zoneName(), result.eventTitle(), result.venueName(),
                result.sessions().stream().map(TicketSessionResponse::from).toList());
    }
}
