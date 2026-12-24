package com.ticketon.api.invitation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.invitation.AdjacentSeats;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Optional;

/** 연석 추천. */
@Schema(description = "연석 추천")
public record RecommendedSeatsResponse(
        @Schema(description = "추천한 좌석 id — 앞 열부터, 같은 열은 번호 순. 붙은 자리가 없으면 비어 있다", requiredMode = REQUIRED) List<Long> seatIds,
        @Schema(description = "몇 열에 걸치는지 — 1이나 2. 추천이 없으면 0", example = "2", requiredMode = REQUIRED) int rowCount) {

    static RecommendedSeatsResponse from(Optional<AdjacentSeats> recommended) {
        return recommended.map(seats -> new RecommendedSeatsResponse(seats.seatIds(), seats.rowCount()))
                .orElseGet(() -> new RecommendedSeatsResponse(List.of(), 0));
    }
}
