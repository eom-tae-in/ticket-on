package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.eventchange.port.in.PerformerChangePreviewResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/** 출연자 변경 알림 창({@link PerformerChangePreviewResult}). */
@Schema(description = "출연자 변경 알림 창")
public record PerformerChangePreviewResponse(
        @Schema(description = "회차 날짜", example = "2027-03-15", requiredMode = REQUIRED)
        LocalDate date,
        @Schema(description = "회차 시작 시각. 종일형이면 없다", example = "19:30", type = "string", requiredMode = NOT_REQUIRED, nullable = true)
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
        LocalTime startTime,
        @Schema(description = "지금 출연 칸. 비워 두었으면 없다 — 있으면 바뀐 출연을 함께 보내야 한다", example = "김배우 · 박배우",
                requiredMode = NOT_REQUIRED, nullable = true)
        String performers,
        @Schema(description = "이때부터 알릴 수 없다", example = "2027-03-15T19:30:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime closesAt,
        @Schema(description = "알림을 받을 예매자 수(사람)", example = "47", requiredMode = REQUIRED)
        int bookers,
        @Schema(description = "그 회차의 유효한 예매 티켓 장수", example = "89", requiredMode = REQUIRED)
        int tickets,
        @Schema(description = "그중 묶음권 장수 — 취소 대신 그날만 포기할 수 있다", example = "4", requiredMode = REQUIRED)
        int bundleTickets,
        @Schema(description = "알림을 받을 초대권 수(건)", example = "2", requiredMode = REQUIRED)
        int invitations) {

    static PerformerChangePreviewResponse from(PerformerChangePreviewResult result) {
        return new PerformerChangePreviewResponse(result.date(), result.startTime(), result.performers(),
                result.closesAt().atZone(KoreanTime.ZONE).toOffsetDateTime(), result.bookers(), result.tickets(), result.bundleTickets(),
                result.invitations());
    }
}
