package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.checkin.port.in.CheckinDeskResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "검표 화면의 머리와 입구 선택")
public record CheckinDeskResponse(
        @Schema(description = "행사 제목", example = "늦여름 페스티벌 2026", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "연령 제한 행사라 \"신분증 확인\"을 늘 띄우는지", requiredMode = REQUIRED)
        boolean idCheckRequired,

        @Schema(description = "운영진이 연 화면인지 — [티켓 없이 입장 처리]는 운영진에게만 있다", requiredMode = REQUIRED)
        boolean staff,

        @Schema(description = "지금 검표할 회차. 회차가 없으면 없다", requiredMode = NOT_REQUIRED)
        CheckinDeskSessionResponse session,

        @Schema(description = "입구 목록", requiredMode = REQUIRED)
        List<CheckinEntranceResponse> entrances,

        @Schema(description = "이 기기가 고른 입구 id. 고르지 않았거나 지워졌으면 없다", example = "12", requiredMode = NOT_REQUIRED)
        Long selectedEntranceId) {

    static CheckinDeskResponse from(CheckinDeskResult result) {
        return new CheckinDeskResponse(result.eventTitle(), result.idCheckRequired(), result.staff(),
                result.session() == null ? null : CheckinDeskSessionResponse.from(result.session()),
                result.entrances().stream().map(entrance -> new CheckinEntranceResponse(entrance.entranceId(), entrance.name())).toList(),
                result.selectedEntranceId());
    }

    @Schema(description = "검표 화면의 입구")
    public record CheckinEntranceResponse(
            @Schema(description = "입구 id", example = "12", requiredMode = REQUIRED)
            long entranceId,

            @Schema(description = "이름", example = "정문", requiredMode = REQUIRED)
            String name) {
    }

    @Schema(description = "지금 검표할 회차")
    public record CheckinDeskSessionResponse(
            @Schema(description = "회차 날짜", example = "2026-08-29", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "시작 시각. 종일형이면 없다", type = "string", example = "19:00", requiredMode = NOT_REQUIRED)
            @JsonFormat(pattern = "HH:mm")
            LocalTime startTime,

            @Schema(description = "행사의 며칠째인지", example = "2", requiredMode = REQUIRED)
            int dayNumber,

            @Schema(description = "행사가 모두 며칠인지", example = "3", requiredMode = REQUIRED)
            int dayCount,

            @Schema(description = "검표가 열리는 시각", example = "2026-08-29T11:00:00+09:00", requiredMode = REQUIRED)
            OffsetDateTime checkinOpensAt) {

        static CheckinDeskSessionResponse from(CheckinDeskResult.Session session) {
            return new CheckinDeskSessionResponse(session.date(), session.startTime(), session.dayNumber(), session.dayCount(),
                    session.checkinOpensAt().atZone(KoreanTime.ZONE).toOffsetDateTime());
        }
    }
}
