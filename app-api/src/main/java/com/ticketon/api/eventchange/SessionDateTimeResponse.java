package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;

/** 회차의 날짜와 시각. */
@Schema(description = "회차의 날짜와 시각")
public record SessionDateTimeResponse(
        @Schema(description = "날짜", example = "2027-05-08", requiredMode = REQUIRED)
        LocalDate date,
        @Schema(description = "시작 시각. 종일형이면 없다", example = "19:00", type = "string", nullable = true)
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
        LocalTime startTime,
        @Schema(description = "종료 시각. 비워 두었거나 종일형이면 없다", example = "21:00", type = "string", nullable = true)
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
        LocalTime endTime) {

    public static SessionDateTimeResponse from(DateAndTime time) {
        return new SessionDateTimeResponse(time.date(), time.startTime(), time.endTime());
    }
}
