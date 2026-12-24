package com.ticketon.api.account;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.account.port.in.AudienceWithdrawalCheckResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "회원 탈퇴를 할 수 있는지")
public record AudienceWithdrawalResponse(
        @Schema(description = "공연 전 티켓 수. 0이 아니면 탈퇴할 수 없다", example = "3", requiredMode = REQUIRED)
        int upcomingTicketCount) {

    static AudienceWithdrawalResponse from(AudienceWithdrawalCheckResult result) {
        return new AudienceWithdrawalResponse(result.upcomingTicketCount());
    }
}
