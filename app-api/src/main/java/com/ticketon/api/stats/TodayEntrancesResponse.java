package com.ticketon.api.stats;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

@Schema(description = "오늘 입구별 입장")
public record TodayEntrancesResponse(
        @Schema(description = "들어온 사람이 있는 입구", requiredMode = REQUIRED)
        List<TodayEntranceResponse> entrances) {

    static TodayEntrancesResponse from(Map<Long, Integer> entrances) {
        return new TodayEntrancesResponse(entrances.entrySet().stream()
                .map(entry -> new TodayEntranceResponse(entry.getKey(), entry.getValue()))
                .toList());
    }

    @Schema(description = "입구 하나의 오늘 입장")
    public record TodayEntranceResponse(
            @Schema(description = "입구 id", example = "12", requiredMode = REQUIRED)
            long entranceId,

            @Schema(description = "들어온 티켓 수", example = "78", requiredMode = REQUIRED)
            int enteredCount) {
    }
}
