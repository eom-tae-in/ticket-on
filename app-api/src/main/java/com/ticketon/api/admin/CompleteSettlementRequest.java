package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.application.admin.port.in.CompleteSettlementCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 정산 완료. 관리자가 보고 보낸 금액과 계좌를 함께 받아, 그사이 바뀌었으면 거절한다.
 *
 * @param balance       화면에서 본 정산액
 * @param accountNumber 화면에서 본 계좌번호
 */
@Schema(description = "정산 완료 — 화면에서 본 금액과 계좌를 그대로 보낸다")
public record CompleteSettlementRequest(
        @Schema(description = "화면에서 본 정산액(원). 음수일 수 있다", example = "26524000", requiredMode = REQUIRED)
        @NotNull(message = "정산액이 필요합니다.")
        Long balance,
        @Schema(description = "화면에서 본 계좌번호", example = "110-123-456789", requiredMode = REQUIRED)
        @FilledText(message = "계좌번호가 필요합니다.")
        String accountNumber) {

    CompleteSettlementCommand toCommand(AccountRef admin, long eventId) {
        return new CompleteSettlementCommand(admin, eventId, balance, accountNumber);
    }

    @Override
    public String toString() {
        return "CompleteSettlementRequest[****]";
    }
}
