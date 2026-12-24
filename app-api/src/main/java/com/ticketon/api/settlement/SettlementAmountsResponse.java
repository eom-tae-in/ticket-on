package com.ticketon.api.settlement;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.settlement.SettlementAmounts;
import io.swagger.v3.oas.annotations.media.Schema;

/** 정산 내역의 금액({@link SettlementAmounts}). 빼는 돈도 양수로 준다. */
@Schema(description = "정산 내역의 금액(원). 빼는 돈도 양수로 준다")
public record SettlementAmountsResponse(
        @Schema(description = "총 판매액", example = "27800000", requiredMode = REQUIRED)
        long sales,
        @Schema(description = "환불액. 취소 수수료를 뺀, 실제로 돌려준 돈", example = "1240000", requiredMode = REQUIRED)
        long refunds,
        @Schema(description = "순매출 — 판매에서 환불을 뺀 값", example = "26560000", requiredMode = REQUIRED)
        long netSales,
        @Schema(description = "배상액", example = "36000", requiredMode = REQUIRED)
        long compensation,
        @Schema(description = "지연 환급액", example = "0", requiredMode = REQUIRED)
        long delayRefund,
        @Schema(description = "수수료. 지금은 늘 0", example = "0", requiredMode = REQUIRED)
        long fee,
        @Schema(description = "앞선 정산에서 남은 미수금", example = "0", requiredMode = REQUIRED)
        long previousReceivable,
        @Schema(description = "정산액. 마이너스면 주최자에게 받을 돈이다", example = "26524000", requiredMode = REQUIRED)
        long balance) {

    public static SettlementAmountsResponse from(SettlementAmounts amounts) {
        return new SettlementAmountsResponse(amounts.sales().won(), amounts.refunds().won(), amounts.netSales().won(),
                amounts.compensation().won(), amounts.delayRefund().won(), amounts.fee().won(), amounts.previousReceivable().won(),
                amounts.balance().won());
    }
}
