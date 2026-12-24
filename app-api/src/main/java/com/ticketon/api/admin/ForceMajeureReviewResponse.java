package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.admin.query.ForceMajeureReview;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

/** 불가항력 확인 화면({@link ForceMajeureReview}). */
@Schema(description = "불가항력 확인 화면")
public record ForceMajeureReviewResponse(
        @Schema(description = "주최자 취소 이력 id", example = "31", requiredMode = REQUIRED)
        long cancellationId,
        @Schema(description = "주최자명", example = "한강 페스티벌", requiredMode = REQUIRED)
        String organizerName,
        @Schema(description = "행사 이름", example = "여름밤 페스티벌", requiredMode = REQUIRED)
        String eventTitle,
        @Schema(description = "무엇을 취소했는지", example = "회차 취소", requiredMode = REQUIRED)
        String reason,
        @ArraySchema(arraySchema = @Schema(description = "취소하거나 멈춘 회차 — 날짜 순", requiredMode = REQUIRED))
        List<ReviewedSessionResponse> sessions,
        @Schema(description = "주최자가 적은 까닭", example = "태풍 경보로 서울시가 야외 행사 중지를 요청했습니다.", requiredMode = REQUIRED)
        String explanation,
        @Schema(description = "취소한 시각", example = "2027-08-28T18:00:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime occurredAt,
        @Schema(description = "배상을 보류한 예매자 수(사람)", example = "800", requiredMode = REQUIRED)
        int bookers,
        @Schema(description = "그때 환불한 합계(원)", example = "28000000", requiredMode = REQUIRED)
        long refundAmount,
        @Schema(description = "결제 업체가 아직 끝내지 않은 환불이 있는지", requiredMode = REQUIRED)
        boolean refundsOpen,
        @Schema(description = "보류한 배상 합계(원)", example = "2800000", requiredMode = REQUIRED)
        long heldAmount,
        @Schema(description = "정한 것", requiredMode = REQUIRED)
        CompensationDecisionCode decision,
        @Schema(description = "정한 시각. 기다리는 중이면 없다", nullable = true)
        OffsetDateTime decidedAt) {

    static ForceMajeureReviewResponse from(ForceMajeureReview review) {
        return new ForceMajeureReviewResponse(review.cancellationId(), review.organizerName(), review.eventTitle(), review.reason().label(),
                review.sessions().stream().map(session -> new ReviewedSessionResponse(session.date(), session.startTime())).toList(),
                review.explanation(), korean(review.occurredAt()), review.bookers(), review.refundAmount(), review.refundsOpen(),
                review.heldAmount(), CompensationDecisionCode.from(review.decision()),
                review.decidedAt() == null ? null : korean(review.decidedAt()));
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 취소하거나 멈춘 회차. */
    @Schema(description = "취소하거나 멈춘 회차")
    public record ReviewedSessionResponse(
            @Schema(description = "날짜", example = "2027-08-29", requiredMode = REQUIRED)
            LocalDate date,
            @Schema(description = "시작 시각. 종일형이면 없다", example = "19:30", type = "string", nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime startTime) {
    }
}
