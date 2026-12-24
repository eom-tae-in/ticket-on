package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.NewFloorPlanResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 새 배치도와 재배정 안. */
@Schema(description = "새 배치도와 재배정 안")
public record NewFloorPlanResponse(
        @Schema(description = "배치도를 고치는 초안 행사 id. 아직 시작하지 않았으면 없다", example = "77", nullable = true)
        Long draftEventId,
        @Schema(description = "구역의 이름 · 가격 · 정원이 지금과 같은지. 다르면 신청할 수 없다", requiredMode = REQUIRED)
        boolean zonesMatch,
        @Schema(description = "재배정 안", requiredMode = REQUIRED)
        ReassignmentResponse reassignment,
        @ArraySchema(arraySchema = @Schema(description = "구역마다 고를 수 있는 새 좌석", requiredMode = REQUIRED))
        List<ZoneSeatsResponse> zones) {

    static NewFloorPlanResponse from(NewFloorPlanResult result) {
        return new NewFloorPlanResponse(result.draftEventId(), result.zonesMatch(), ReassignmentResponse.from(result.reassignment()),
                result.zones().stream().map(zone -> new ZoneSeatsResponse(zone.zoneName(),
                        zone.seats().stream().map(seat -> new NewSeatResponse(seat.seatId(), seat.label())).toList())).toList());
    }

    /** 구역과 그 구역의 새 좌석. */
    @Schema(description = "구역과 그 구역의 새 좌석")
    public record ZoneSeatsResponse(
            @Schema(description = "구역", example = "R석", requiredMode = REQUIRED)
            String zoneName,
            @ArraySchema(arraySchema = @Schema(description = "새 좌석 — 앞자리 순", requiredMode = REQUIRED))
            List<NewSeatResponse> seats) {
    }

    /** 고를 수 있는 새 좌석. */
    @Schema(description = "고를 수 있는 새 좌석")
    public record NewSeatResponse(
            @Schema(description = "좌석 id", example = "9001", requiredMode = REQUIRED)
            long seatId,
            @Schema(description = "좌석", example = "3열 7번", requiredMode = REQUIRED)
            String label) {
    }
}
