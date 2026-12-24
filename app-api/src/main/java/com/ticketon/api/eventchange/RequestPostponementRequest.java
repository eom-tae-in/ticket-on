package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.SessionTimeFields;
import com.ticketon.api.event.SessionTimeOrder;
import com.ticketon.api.event.WholeMinute;
import com.ticketon.api.validation.FilledText;
import com.ticketon.application.eventchange.port.in.RequestPostponementCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

/** 연기 신청. */
@Schema(description = "연기 신청")
@SessionTimeOrder
public record RequestPostponementRequest(
        @Schema(description = "새 날짜 — 한국 날짜", example = "2027-05-15", requiredMode = REQUIRED)
        @NotNull(message = "새 날짜를 입력해 주세요.")
        LocalDate date,

        @Schema(description = "새 시작 시각 — 회차형은 필수, 종일형은 비운다", example = "19:00", type = "string", pattern = "^([01][0-9]|2[0-3]):[0-5][0-9](:00)?$",
                requiredMode = NOT_REQUIRED, nullable = true)
        @WholeMinute
        LocalTime startTime,

        @Schema(description = "새 종료 시각 — 선택. 시작보다 늦게", example = "21:00", type = "string", pattern = "^([01][0-9]|2[0-3]):[0-5][0-9](:00)?$",
                requiredMode = NOT_REQUIRED, nullable = true)
        @WholeMinute
        LocalTime endTime,

        @Schema(description = "사유 — 승인되면 예매자에게 그대로 전달된다. 200자까지", example = "출연 배우의 부상으로 공연을 한 주 미룹니다.", requiredMode = REQUIRED)
        @FilledText(message = "사유를 입력해 주세요.")
        @ChangeReasonRule
        String reason) implements SessionTimeFields {

    RequestPostponementCommand toCommand(ActingStaff actingStaff, long eventId, long sessionId) {
        return new RequestPostponementCommand(actingStaff, eventId, sessionId,
                new DateAndTime(date, startTime, startTime == null ? null : endTime), new ChangeReason(reason));
    }
}
