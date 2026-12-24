package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.settlement.SettlementAmountsResponse;
import com.ticketon.application.admin.port.in.ReceivableReviewResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 미수금 납부 확인 화면({@link ReceivableReviewResult}). */
@Schema(description = "미수금 납부 확인 화면")
public record ReceivableReviewResponse(
        @Schema(description = "미수금 id", example = "4", requiredMode = REQUIRED)
        long receivableId,
        @Schema(description = "주최자 id", example = "3", requiredMode = REQUIRED)
        long organizerId,
        @Schema(description = "주최자명", example = "별빛기획", requiredMode = REQUIRED)
        String organizerName,
        @Schema(description = "미수금이 생긴 행사 id", example = "12", requiredMode = REQUIRED)
        long eventId,
        @Schema(description = "미수금이 생긴 행사", example = "겨울밤 콘서트", requiredMode = REQUIRED)
        String eventTitle,
        @Schema(description = "그 행사가 끝난 날. 모두 취소된 행사는 취소한 날", example = "2026-11-20", requiredMode = REQUIRED)
        LocalDate eventEndedOn,
        @Schema(description = "그 행사의 모든 회차가 취소됐는지", requiredMode = REQUIRED)
        boolean eventCancelled,
        @Schema(description = "그 행사의 정산 금액", requiredMode = REQUIRED)
        SettlementAmountsResponse amounts,
        @Schema(description = "받을 미수금(원)", example = "480000", requiredMode = REQUIRED)
        long amount,
        @Schema(description = "미수금이 생긴 날. 입금일은 이날부터 오늘까지다", example = "2026-11-30", requiredMode = REQUIRED)
        LocalDate arisenOn,
        @Schema(description = "상태", requiredMode = REQUIRED)
        ReceivableStatusCode status,
        @Schema(description = "확인한 입금일. 확인하기 전이면 없다", example = "2026-12-05", requiredMode = NOT_REQUIRED)
        LocalDate paidOn) {

    static ReceivableReviewResponse from(ReceivableReviewResult result) {
        return new ReceivableReviewResponse(result.receivable().id().orElseThrow(), result.receivable().organizerId(),
                result.event().organizerName(), result.event().eventId(), result.event().title(), result.event().endedOn(),
                result.event().cancelled(), SettlementAmountsResponse.from(result.amounts()), result.receivable().amount().won(),
                KoreanTime.toDate(result.receivable().arisenAt()), ReceivableStatusCode.from(result.receivable().status()),
                result.receivable().paidOn().orElse(null));
    }
}
