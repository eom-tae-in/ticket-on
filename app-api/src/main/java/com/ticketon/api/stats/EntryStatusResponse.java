package com.ticketon.api.stats;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.stats.port.in.EntryStatusResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "입장 현황")
public record EntryStatusResponse(
        @Schema(description = "볼 수 있는 회차. 취소된 회차는 없다", requiredMode = REQUIRED)
        List<EntryStatusSessionResponse> sessions,

        @Schema(description = "지금 보는 회차의 숫자. 회차가 없는 행사면 없다", requiredMode = NOT_REQUIRED)
        SessionEntryStatusResponse selected,

        @Schema(description = "몇 시 기준인지", requiredMode = REQUIRED)
        OffsetDateTime countedAt) {

    static EntryStatusResponse from(EntryStatusResult result) {
        return new EntryStatusResponse(result.sessions().stream()
                .map(session -> new EntryStatusSessionResponse(session.sessionId(), session.date(), session.startTime(), session.dayNumber()))
                .toList(), result.selected() == null ? null : SessionEntryStatusResponse.from(result.selected()), korean(result.now()));
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    @Schema(description = "고를 수 있는 회차")
    public record EntryStatusSessionResponse(
            @Schema(description = "회차 id", example = "31", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "날짜", example = "2026-08-29", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "시작 시각. 종일형이면 없다", type = "string", example = "19:00", requiredMode = NOT_REQUIRED)
            @JsonFormat(pattern = "HH:mm")
            LocalTime startTime,

            @Schema(description = "행사의 며칠째인지", example = "2", requiredMode = REQUIRED)
            int dayNumber) {
    }

    @Schema(description = "한 회차의 입장 현황")
    public record SessionEntryStatusResponse(
            @Schema(description = "회차 id", example = "31", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "입장한 티켓 수. 다시 들어와도 한 번만 센다", example = "655", requiredMode = REQUIRED)
            int enteredCount,

            @Schema(description = "들어올 수 있던 예매 티켓", example = "766", requiredMode = REQUIRED)
            int bookedTicketCount,

            @Schema(description = "그중 입장한 티켓", example = "640", requiredMode = REQUIRED)
            int bookedEnteredCount,

            @Schema(description = "예매 티켓의 입장률(%). 팔린 표가 없으면 없다", example = "84", requiredMode = NOT_REQUIRED)
            Integer bookedEntryRatePercent,

            @Schema(description = "들어올 수 있던 초대권 티켓", example = "20", requiredMode = REQUIRED)
            int invitedTicketCount,

            @Schema(description = "그중 입장한 티켓", example = "15", requiredMode = REQUIRED)
            int invitedEnteredCount,

            @Schema(description = "티켓 없이 입장한 인원", example = "3", requiredMode = REQUIRED)
            int ticketlessHeadCount,

            @Schema(description = "티켓 없이 입장 처리한 횟수", example = "2", requiredMode = REQUIRED)
            int ticketlessEntryCount,

            @Schema(description = "강제 통과한 건수", example = "5", requiredMode = REQUIRED)
            int forcedCount,

            @Schema(description = "입구별 입장", requiredMode = REQUIRED)
            List<EntranceEntryCountResponse> entrances,

            @Schema(description = "시간대별 막대 하나의 길이(분)", example = "30", requiredMode = REQUIRED)
            int timelineIntervalMinutes,

            @Schema(description = "시간대별 입장. 처음 들어온 때부터 마지막까지", requiredMode = REQUIRED)
            List<EntryTimelineResponse> timeline,

            @Schema(description = "강제 통과 목록", requiredMode = REQUIRED)
            List<ForcedEntryResponse> forcedEntries,

            @Schema(description = "티켓 없이 입장 목록", requiredMode = REQUIRED)
            List<TicketlessEntryResponse> ticketlessEntries,

            @Schema(description = "행사가 끝나고 30일이 지나 목록은 지워지고 숫자만 남았는지", requiredMode = REQUIRED)
            boolean recordsDeleted) {

        static SessionEntryStatusResponse from(EntryStatusResult.SessionStatus status) {
            return new SessionEntryStatusResponse(status.sessionId(), status.entered(), status.bookedTickets(), status.bookedEntered(),
                    status.bookedEntryRate(), status.invitedTickets(), status.invitedEntered(), status.ticketlessHeadCount(),
                    status.ticketlessEntries(), status.forced(),
                    status.entrances().stream()
                            .map(entrance -> new EntranceEntryCountResponse(entrance.entranceId(), entrance.name(), entrance.entered())).toList(),
                    (int) status.timelineInterval().toMinutes(),
                    status.timeline().stream().map(bar -> new EntryTimelineResponse(korean(bar.startsAt()), bar.entered())).toList(),
                    status.forcedEntries().stream()
                            .map(entry -> new ForcedEntryResponse(korean(entry.enteredAt()), entry.entranceName(), entry.ticketLabel())).toList(),
                    status.ticketlessList().stream()
                            .map(entry -> new TicketlessEntryResponse(korean(entry.enteredAt()), entry.entranceName(), entry.headCount(),
                                    entry.reason(), entry.staffNickname())).toList(),
                    status.recordsDeleted());
        }
    }

    @Schema(description = "입구 하나의 입장")
    public record EntranceEntryCountResponse(
            @Schema(description = "입구 id", example = "12", requiredMode = REQUIRED)
            long entranceId,

            @Schema(description = "입구 이름", example = "정문", requiredMode = REQUIRED)
            String name,

            @Schema(description = "들어온 티켓 수", example = "412", requiredMode = REQUIRED)
            int enteredCount) {
    }

    @Schema(description = "시간대 하나의 입장")
    public record EntryTimelineResponse(
            @Schema(description = "그 시간대가 시작하는 시각", requiredMode = REQUIRED)
            OffsetDateTime startsAt,

            @Schema(description = "들어온 티켓 수", example = "246", requiredMode = REQUIRED)
            int enteredCount) {
    }

    @Schema(description = "강제 통과 한 건")
    public record ForcedEntryResponse(
            @Schema(description = "시각", requiredMode = REQUIRED)
            OffsetDateTime enteredAt,

            @Schema(description = "입구", example = "정문", requiredMode = REQUIRED)
            String entranceName,

            @Schema(description = "구역과 좌석", example = "12열 7번", requiredMode = REQUIRED)
            String ticketLabel) {
    }

    @Schema(description = "티켓 없이 입장 한 건")
    public record TicketlessEntryResponse(
            @Schema(description = "시각", requiredMode = REQUIRED)
            OffsetDateTime enteredAt,

            @Schema(description = "입구", example = "정문", requiredMode = REQUIRED)
            String entranceName,

            @Schema(description = "인원", example = "1", requiredMode = REQUIRED)
            int headCount,

            @Schema(description = "사유", example = "폰이 꺼짐", requiredMode = REQUIRED)
            String reason,

            @Schema(description = "처리한 운영진의 닉네임", example = "여름밤산책", requiredMode = REQUIRED)
            String staffNickname) {
    }
}
