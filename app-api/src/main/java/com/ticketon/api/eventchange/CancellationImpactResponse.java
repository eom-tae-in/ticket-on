package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.eventchange.port.in.CancellationImpact;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 취소하면 돌려줄 것({@link CancellationImpact}). */
@Schema(description = "취소하면 돌려줄 것 — 그사이 예매가 바뀌면 실제 금액은 달라진다")
public record CancellationImpactResponse(
        @Schema(description = "예매자 수(사람)", example = "47", requiredMode = REQUIRED)
        int bookers,

        @Schema(description = "환불하는 예매 티켓 장수", example = "89", requiredMode = REQUIRED)
        int tickets,

        @Schema(description = "함께 못 쓰게 되는 초대권 티켓 장수", example = "2", requiredMode = REQUIRED)
        int invitationTickets,

        @ArraySchema(arraySchema = @Schema(description = "구역과 금액이 같은 티켓끼리 묶은 환불", requiredMode = REQUIRED))
        List<RefundLineResponse> refundLines,

        @Schema(description = "환불 합계(원)", example = "3160000", requiredMode = REQUIRED)
        long refundAmount,

        @Schema(description = "배상 합계(원) — 불가항력이면 관리자 확인까지 보류한다", example = "316000", requiredMode = REQUIRED)
        long compensation) {

    static CancellationImpactResponse from(CancellationImpact impact) {
        return new CancellationImpactResponse(impact.bookers(), impact.tickets(), impact.invitationTickets(),
                impact.refundLines().stream().map(RefundLineResponse::from).toList(), impact.refundAmount(), impact.compensation());
    }
}
