package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.api.event.EventCorrectionTargetCode;
import com.ticketon.api.event.EventReportReasonCode;
import com.ticketon.api.event.EventStatusCode;
import com.ticketon.application.admin.port.in.EventReportsReviewResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

/** 신고 처리 화면({@link EventReportsReviewResult}). */
@Schema(description = "신고 처리 화면")
public record EventReportsReviewResponse(
        @Schema(description = "행사 id", example = "12", requiredMode = REQUIRED)
        long eventId,

        @Schema(description = "행사 이름", example = "낭독의 밤", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "행사 화면을 여는 공개 주소", requiredMode = REQUIRED)
        String publicAddress,

        @Schema(description = "주최자 id", example = "3", requiredMode = REQUIRED)
        long organizerId,

        @Schema(description = "주최자명", example = "늦여름", requiredMode = REQUIRED)
        String organizerName,

        @Schema(description = "소유자 이메일 — 주최자에게 확인할 때 쓴다. 닫힌 주최자면 없다", example = "junghoon@example.com", nullable = true)
        String ownerEmail,

        @Schema(description = "지금 행사 상태", requiredMode = REQUIRED)
        EventStatusCode eventStatus,

        @Schema(description = "주최자가 고칠 수 있는 행사인지. 아니면 수정 요청 대신 페이지를 내린다", requiredMode = REQUIRED)
        boolean correctable,

        @Schema(description = "페이지가 이미 내려가 있는지", requiredMode = REQUIRED)
        boolean pageTakenDown,

        @ArraySchema(arraySchema = @Schema(description = "기다리는 신고 — 받은 순서", requiredMode = REQUIRED))
        List<EventReportItem> reports,

        @ArraySchema(arraySchema = @Schema(description = "회차 — 날짜 순", requiredMode = REQUIRED))
        List<ReportedEventSession> sessions,

        @ArraySchema(arraySchema = @Schema(description = "행사 변경 이력 — 바뀐 순서", requiredMode = REQUIRED))
        List<EventContentChange> changes,

        @ArraySchema(arraySchema = @Schema(description = "주최자가 알린 출연자 변경 — 알린 순서", requiredMode = REQUIRED))
        List<PerformerNoticeItem> performerNotices) {

    static EventReportsReviewResponse from(EventReportsReviewResult result) {
        return new EventReportsReviewResponse(result.eventId(), result.eventTitle(), result.publicAddress(), result.organizerId(),
                result.organizerName(), result.ownerEmail(), EventStatusCode.from(result.eventStatus()), result.correctable(),
                result.pageTakenDown(),
                result.reports().stream().map(report -> new EventReportItem(EventReportReasonCode.from(report.reason()), report.content(),
                        korean(report.receivedAt()), report.reporterEmail())).toList(),
                result.sessions().stream().map(session -> new ReportedEventSession(session.sessionId(), session.date(), session.startTime(),
                        session.started(), session.cancelled())).toList(),
                result.changes().stream().map(change -> new EventContentChange(EventCorrectionTargetCode.from(change.target()),
                        change.sessionDate(), change.sessionStartTime(), change.previousContent(), change.newContent(), korean(change.validFrom()),
                        change.changedByNickname(), change.noticeSent())).toList(),
                result.performerNotices().stream().map(notice -> new PerformerNoticeItem(notice.sessionDate(), notice.startTime(),
                        notice.description(), korean(notice.announcedAt()))).toList());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 신고 하나. */
    @Schema(description = "신고 하나")
    public record EventReportItem(
            @Schema(description = "사유", requiredMode = REQUIRED)
            EventReportReasonCode reason,

            @Schema(description = "직접 적은 내용", nullable = true)
            String content,

            @Schema(description = "받은 시각", requiredMode = REQUIRED)
            OffsetDateTime receivedAt,

            @Schema(description = "신고한 관객의 이메일 — 되풀이되는 허위 신고를 가린다. 탈퇴했으면 없다", nullable = true)
            String reporterEmail) {
    }

    /** 신고된 행사의 회차. */
    @Schema(description = "신고된 행사의 회차")
    public record ReportedEventSession(
            @Schema(description = "회차 id", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "날짜", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "시작 시각. 종일형이면 없다", example = "19:30", type = "string", nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime startTime,

            @Schema(description = "시작 시각이 지났는지", requiredMode = REQUIRED)
            boolean started,

            @Schema(description = "취소한 회차인지", requiredMode = REQUIRED)
            boolean cancelled) {
    }

    /** 변경 이력 한 줄. */
    @Schema(description = "변경 이력 한 줄")
    public record EventContentChange(
            @Schema(description = "바뀐 칸", requiredMode = REQUIRED)
            EventCorrectionTargetCode target,

            @Schema(description = "출연이면 그 회차의 날짜", nullable = true)
            LocalDate sessionDate,

            @Schema(description = "출연이면 그 회차의 시작 시각", example = "19:30", type = "string", nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime sessionStartTime,

            @Schema(description = "바꾸기 전", nullable = true)
            String before,

            @Schema(description = "바꾼 뒤", nullable = true)
            String after,

            @Schema(description = "바꾼 시각", requiredMode = REQUIRED)
            OffsetDateTime changedAt,

            @Schema(description = "바꾼 운영진의 닉네임. 관리자가 대신 바꿨으면 '관리자'", requiredMode = REQUIRED)
            String changedBy,

            @Schema(description = "예매자에게 알렸는지", requiredMode = REQUIRED)
            boolean noticeSent) {
    }

    /** 출연자 변경 알림 하나. */
    @Schema(description = "출연자 변경 알림 하나")
    public record PerformerNoticeItem(
            @Schema(description = "회차 날짜", requiredMode = REQUIRED)
            LocalDate sessionDate,

            @Schema(description = "회차 시작 시각. 종일형이면 없다", example = "19:30", type = "string", nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime startTime,

            @Schema(description = "바뀐 내용", requiredMode = REQUIRED)
            String description,

            @Schema(description = "알린 시각", requiredMode = REQUIRED)
            OffsetDateTime announcedAt) {
    }
}
