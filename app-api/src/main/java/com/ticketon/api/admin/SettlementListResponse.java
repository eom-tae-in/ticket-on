package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.admin.port.in.SettlementToCompleteResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** 정산을 기다리는 행사({@link SettlementToCompleteResult}). */
@Schema(description = "정산을 기다리는 행사")
public record SettlementListResponse(
        @Schema(description = "기한이 가까운 순", requiredMode = REQUIRED)
        List<SettlementListItemResponse> items) {

    static SettlementListResponse from(List<SettlementToCompleteResult> results) {
        return new SettlementListResponse(results.stream().map(SettlementListItemResponse::from).toList());
    }

    @Schema(description = "정산을 기다리는 행사 하나")
    public record SettlementListItemResponse(
            @Schema(description = "행사 id", example = "12", requiredMode = REQUIRED)
            long eventId,
            @Schema(description = "행사 이름", example = "2026 봄 정기공연", requiredMode = REQUIRED)
            String eventTitle,
            @Schema(description = "주최자명", example = "극단 새벽", requiredMode = REQUIRED)
            String organizerName,
            @Schema(description = "끝난 날. 모두 취소된 행사는 취소한 날", example = "2026-12-13", requiredMode = REQUIRED)
            LocalDate endedOn,
            @Schema(description = "모든 회차가 취소됐는지", requiredMode = REQUIRED)
            boolean cancelled,
            @Schema(description = "정산 기한", example = "2026-12-23", requiredMode = REQUIRED)
            LocalDate dueDate,
            @Schema(description = "기한이 다가왔거나 지났는지", requiredMode = REQUIRED)
            boolean highlighted,
            @Schema(description = "정산액(원). 이전 미수금까지 뺐다. 마이너스면 받을 돈이다", example = "26524000", requiredMode = REQUIRED)
            long balance,
            @Schema(description = "불가항력 확인이 끝나지 않아 아직 완료할 수 없는지", requiredMode = REQUIRED)
            boolean compensationUndecided,
            @Schema(description = "영구 정지된 주최자라 정산을 보류하는지", requiredMode = REQUIRED)
            boolean held) {

        static SettlementListItemResponse from(SettlementToCompleteResult result) {
            return new SettlementListItemResponse(result.event().eventId(), result.event().title(), result.event().organizerName(),
                    result.event().endedOn(), result.event().cancelled(), result.dueDate(), result.deadlineApproaching(),
                    result.balance().won(), result.event().compensationUndecided(), result.event().held());
        }
    }
}
