package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.eventchange.EventChangeRequestKindCode;
import com.ticketon.api.eventchange.ReassignmentResponse;
import com.ticketon.api.eventchange.SessionMoveResponse;
import com.ticketon.api.eventchange.VenueMoveResponse;
import com.ticketon.application.eventchange.port.in.EventChangeReviewResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/** 연기 · 장소 변경 승인 화면({@link EventChangeReviewResult}). */
@Schema(description = "연기 · 장소 변경 승인 화면")
public record EventChangeReviewResponse(
        @Schema(description = "신청 id", example = "7", requiredMode = REQUIRED)
        long requestId,
        @Schema(description = "종류", requiredMode = REQUIRED)
        EventChangeRequestKindCode kind,
        @Schema(description = "주최자명", example = "극단 새벽", requiredMode = REQUIRED)
        String organizerName,
        @Schema(description = "행사 이름", example = "새벽의 끝", requiredMode = REQUIRED)
        String eventTitle,
        @Schema(description = "바꾸는 장소. 연기면 없다", nullable = true)
        VenueMoveResponse venue,
        @ArraySchema(arraySchema = @Schema(description = "옮기는 회차 — 이른 순", requiredMode = REQUIRED))
        List<SessionMoveResponse> sessions,
        @Schema(description = "사유 — 승인하면 예매자에게 전달된다", example = "출연 배우의 부상으로 공연을 한 주 미룹니다.", requiredMode = REQUIRED)
        String reason,
        @Schema(description = "신청한 시각", example = "2027-04-20T10:00:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime requestedAt,
        @Schema(description = "바뀌는 회차의 예매 티켓 수", example = "48", requiredMode = REQUIRED)
        int bookingTickets,
        @Schema(description = "바뀌는 회차의 초대권 티켓 수", example = "2", requiredMode = REQUIRED)
        int invitationTickets,
        @Schema(description = "좌석 배치도 함께 바꾸는지", requiredMode = REQUIRED)
        boolean newFloorPlan,
        @Schema(description = "재배정 안. 승인했으면 재배정표", requiredMode = REQUIRED)
        ReassignmentResponse reassignment,
        @Schema(description = "상태", requiredMode = REQUIRED)
        EventChangeRequestStatusCode status,
        @Schema(description = "처리한 시각. 기다리는 중이면 없다", nullable = true)
        OffsetDateTime closedAt,
        @Schema(description = "반려 사유", nullable = true)
        String rejectionReason) {

    static EventChangeReviewResponse from(EventChangeReviewResult review) {
        return new EventChangeReviewResponse(review.requestId(), EventChangeRequestKindCode.from(review.kind()), review.organizerName(),
                review.eventTitle(), review.venueMove() == null ? null : VenueMoveResponse.from(review.venueMove()),
                review.sessionMoves().stream().map(SessionMoveResponse::from).toList(), review.reason(), korean(review.requestedAt()),
                review.bookingTickets(), review.invitationTickets(), review.newFloorPlan(), ReassignmentResponse.from(review.reassignment()),
                EventChangeRequestStatusCode.from(review.status()),
                review.closedAt() == null ? null : korean(review.closedAt()), review.rejectionReason());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }
}
