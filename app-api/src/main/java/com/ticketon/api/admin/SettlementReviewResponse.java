package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.settlement.SettlementAmountsResponse;
import com.ticketon.application.admin.port.in.SettlementReviewResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.organizer.SettlementAccount;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 정산 완료 확인 화면({@link SettlementReviewResult}). */
@Schema(description = "정산 완료 확인 화면")
public record SettlementReviewResponse(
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
        @Schema(description = "금액. 마친 정산이면 그때의 금액이다", requiredMode = REQUIRED)
        SettlementAmountsResponse amounts,
        @Schema(description = "받는 계좌. 마친 정산이면 그때의 계좌이고, 정산 계좌가 없는 주최자면 없다", requiredMode = NOT_REQUIRED)
        PayoutAccountResponse account,
        @Schema(description = "불가항력 확인이 끝나지 않아 아직 완료할 수 없는지", requiredMode = REQUIRED)
        boolean compensationUndecided,
        @Schema(description = "영구 정지된 주최자라 정산을 보류하는지", requiredMode = REQUIRED)
        boolean held,
        @Schema(description = "정산을 마친 시각. 마치기 전이면 없다", requiredMode = NOT_REQUIRED)
        OffsetDateTime completedAt) {

    static SettlementReviewResponse from(SettlementReviewResult result) {
        return new SettlementReviewResponse(result.event().eventId(), result.event().title(), result.event().organizerName(),
                result.event().endedOn(), result.event().cancelled(), result.dueDate(), SettlementAmountsResponse.from(result.amounts()),
                PayoutAccountResponse.from(result.account()), result.event().compensationUndecided(), result.event().held(),
                result.completedAt() == null ? null : result.completedAt().atZone(KoreanTime.ZONE).toOffsetDateTime());
    }

    @Schema(description = "정산금을 받는 계좌 — 번호 전체")
    public record PayoutAccountResponse(
            @Schema(description = "은행", example = "새벽은행", requiredMode = REQUIRED)
            String bankName,
            @Schema(description = "계좌번호", example = "110-123-456789", requiredMode = REQUIRED)
            String accountNumber,
            @Schema(description = "예금주", example = "박정훈", requiredMode = REQUIRED)
            String accountHolder) {

        static PayoutAccountResponse from(SettlementAccount account) {
            return account == null ? null
                    : new PayoutAccountResponse(account.bankName(), account.accountNumber(), account.accountHolder());
        }

        @Override
        public String toString() {
            return "PayoutAccountResponse[****]";
        }
    }
}
