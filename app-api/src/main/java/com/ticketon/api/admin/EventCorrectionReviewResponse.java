package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.api.event.EventCorrectionTargetCode;
import com.ticketon.application.admin.port.in.EventCorrectionReviewResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventCorrectionRequest;
import com.ticketon.domain.event.EventCorrectionStatus;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

/** 수정 완료 확인 화면({@link EventCorrectionReviewResult}). */
@Schema(description = "수정 완료 확인 화면")
public record EventCorrectionReviewResponse(
        @Schema(description = "수정 요청 id", example = "7", requiredMode = REQUIRED)
        long correctionId,

        @Schema(description = "행사 id", example = "12", requiredMode = REQUIRED)
        long eventId,

        @Schema(description = "행사 이름", example = "봄밤의 낭독극", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "행사 화면을 여는 공개 주소", requiredMode = REQUIRED)
        String publicAddress,

        @Schema(description = "주최자 id", example = "3", requiredMode = REQUIRED)
        long organizerId,

        @Schema(description = "주최자명", example = "늦여름", requiredMode = REQUIRED)
        String organizerName,

        @Schema(description = "상태", requiredMode = REQUIRED)
        EventCorrectionStatusCode status,

        @Schema(description = "기한이 지났는데 아직 고치지 않았는지", requiredMode = REQUIRED)
        boolean overdue,

        @Schema(description = "페이지가 내려가 있는지", requiredMode = REQUIRED)
        boolean pageTakenDown,

        @Schema(description = "고칠 곳", requiredMode = REQUIRED)
        EventCorrectionTargetCode target,

        @Schema(description = "요청 내용", requiredMode = REQUIRED)
        String content,

        @Schema(description = "요청한 시각", requiredMode = REQUIRED)
        OffsetDateTime requestedAt,

        @Schema(description = "기한", example = "2027-03-14", requiredMode = REQUIRED)
        LocalDate dueDate,

        @Schema(description = "주최자가 [수정 완료]를 누른 시각. 누르지 않았으면 없다", nullable = true)
        OffsetDateTime fixedAt,

        @ArraySchema(arraySchema = @Schema(description = "요청한 뒤 고친 곳의 앞뒤 — 출연이면 바뀐 회차마다. 바뀐 것이 없으면 빈 목록", requiredMode = REQUIRED))
        List<CorrectedContent> changes) {

    static EventCorrectionReviewResponse from(EventCorrectionReviewResult result) {
        EventCorrectionRequest request = result.request();
        return new EventCorrectionReviewResponse(request.id().orElseThrow(), request.eventId(), result.eventTitle(), result.publicAddress(),
                result.organizerId(), result.organizerName(), EventCorrectionStatusCode.from(request.status()), result.overdue(),
                result.pageTakenDown(), EventCorrectionTargetCode.from(request.target()), request.content(), korean(request.requestedAt()),
                request.dueDate(), request.fixedAt().map(EventCorrectionReviewResponse::korean).orElse(null),
                result.changes().stream().map(change -> new CorrectedContent(change.sessionDate(), change.startTime(), change.before(),
                        change.after())).toList());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 고친 곳의 앞뒤. */
    @Schema(description = "고친 곳의 앞뒤. 포스터면 그림 주소다")
    public record CorrectedContent(
            @Schema(description = "출연이면 그 회차의 날짜", nullable = true)
            LocalDate sessionDate,

            @Schema(description = "출연이면 그 회차의 시작 시각", example = "19:30", type = "string", nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime sessionStartTime,

            @Schema(description = "요청할 때", nullable = true)
            String before,

            @Schema(description = "지금", nullable = true)
            String after) {
    }

    /** 수정 요청 상태의 API 이름. */
    public enum EventCorrectionStatusCode {

        /** 주최자가 고치기를 기다린다. */
        REQUESTED(EventCorrectionStatus.REQUESTED),

        /** 주최자가 고쳤다고 알렸다. */
        FIXED(EventCorrectionStatus.FIXED),

        /** 관리자가 확인했다. */
        CONFIRMED(EventCorrectionStatus.CONFIRMED),

        /** 다시 요청했다. */
        REQUESTED_AGAIN(EventCorrectionStatus.REQUESTED_AGAIN);

        private final EventCorrectionStatus status;

        EventCorrectionStatusCode(EventCorrectionStatus status) {
            this.status = status;
        }

        static EventCorrectionStatusCode from(EventCorrectionStatus status) {
            for (EventCorrectionStatusCode code : values()) {
                if (code.status == status) {
                    return code;
                }
            }
            throw new IllegalArgumentException("API 이름이 없는 수정 요청 상태: " + status);
        }
    }
}
