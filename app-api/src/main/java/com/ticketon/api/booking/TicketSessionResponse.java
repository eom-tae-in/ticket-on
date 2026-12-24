package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.booking.port.in.TicketSessionResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 티켓이 가리키는 회차.
 *
 * @param date      날짜
 * @param startTime 시작 시각. 종일형이면 없다
 * @param endTime   끝나는 시각. 종일형이거나 정하지 않았으면 없다
 * @param forfeited 묶음권에서 이 날을 포기했는지
 * @param cancelled 주최자가 취소한 회차인지
 * @param entered   이 회차에 입장했는지
 */
@Schema(description = "티켓이 가리키는 회차")
public record TicketSessionResponse(
        @Schema(description = "날짜", example = "2027-03-15", requiredMode = REQUIRED)
        LocalDate date,

        @Schema(description = "시작 시각. 종일형이면 없다", example = "19:30", nullable = true)
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,

        @Schema(description = "끝나는 시각. 종일형이거나 정하지 않았으면 없다", example = "21:30", nullable = true)
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,

        @Schema(description = "묶음권에서 이 날을 포기했는지", requiredMode = REQUIRED)
        boolean forfeited,

        @Schema(description = "주최자가 취소한 회차인지", requiredMode = REQUIRED)
        boolean cancelled,

        @Schema(description = "이 회차에 입장했는지. 입장 기록은 행사가 끝나고 30일 뒤 지워진다", requiredMode = REQUIRED)
        boolean entered) {

    public static TicketSessionResponse from(TicketSessionResult result) {
        return new TicketSessionResponse(result.date(), result.startTime(), result.endTime(), result.forfeited(), result.cancelled(),
                result.entered());
    }
}
