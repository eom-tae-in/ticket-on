package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.PendingEventChangeResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/** 승인을 기다리는 신청들. */
@Schema(description = "승인을 기다리는 신청들")
public record PendingEventChangesResponse(
        @ArraySchema(arraySchema = @Schema(description = "신청한 순서대로", requiredMode = REQUIRED))
        List<PendingEventChangeResponse> requests) {

    static PendingEventChangesResponse from(List<PendingEventChangeResult> results) {
        return new PendingEventChangesResponse(results.stream().map(PendingEventChangeResponse::from).toList());
    }

    /** 승인을 기다리는 신청. */
    @Schema(description = "승인을 기다리는 신청")
    public record PendingEventChangeResponse(
            @Schema(description = "신청 id", example = "7", requiredMode = REQUIRED)
            long requestId,
            @Schema(description = "종류", requiredMode = REQUIRED)
            EventChangeRequestKindCode kind,
            @Schema(description = "바꾸는 장소. 연기면 없다", nullable = true)
            VenueMoveResponse venue,
            @ArraySchema(arraySchema = @Schema(description = "옮기는 회차 — 이른 순", requiredMode = REQUIRED))
            List<SessionMoveResponse> sessions,
            @Schema(description = "좌석 배치도 함께 바꾸는지", requiredMode = REQUIRED)
            boolean newFloorPlan,
            @Schema(description = "사유", example = "출연 배우의 부상으로 공연을 한 주 미룹니다.", requiredMode = REQUIRED)
            String reason,
            @Schema(description = "신청한 시각", example = "2027-04-20T10:00:00+09:00", requiredMode = REQUIRED)
            OffsetDateTime requestedAt) {

        private static PendingEventChangeResponse from(PendingEventChangeResult result) {
            return new PendingEventChangeResponse(result.requestId(), EventChangeRequestKindCode.from(result.kind()),
                    result.venueMove() == null ? null : VenueMoveResponse.from(result.venueMove()),
                    result.sessionMoves().stream().map(SessionMoveResponse::from).toList(), result.newFloorPlan(), result.reason(),
                    result.requestedAt().atZone(KoreanTime.ZONE).toOffsetDateTime());
        }
    }
}
