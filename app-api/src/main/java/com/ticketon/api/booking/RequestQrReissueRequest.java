package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.RequestQrReissueCommand;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.policy.ProposedPolicy;
import com.ticketon.domain.ticket.QrReissueReason;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.List;

/**
 * QR 재발행 신청.
 *
 * @param ticketIds  재발행할 티켓
 * @param reason     고른 사유
 * @param reasonText 기타일 때 직접 적은 글
 */
@Schema(description = "QR 재발행 신청")
public record RequestQrReissueRequest(
        @ArraySchema(arraySchema = @Schema(description = "재발행할 티켓 id, 하나 이상", requiredMode = REQUIRED))
        @NotEmpty(message = "재발행할 티켓을 골라 주세요.")
        List<@NotNull(message = "형식이 올바르지 않습니다.") @Positive(message = "형식이 올바르지 않습니다.") Long> ticketIds,

        @Schema(description = "사유", requiredMode = REQUIRED)
        @NotNull(message = "사유를 골라 주세요.")
        QrReissueReasonCode reason,

        @Schema(description = "기타일 때 직접 적은 사유. 다른 사유면 보지 않는다", example = "QR을 다른 사람이 찍어 갔어요", requiredMode = NOT_REQUIRED,
                nullable = true)
        @Size(max = ProposedPolicy.QR_REISSUE_REASON_MAXIMUM_LENGTH, message = "사유는 {max}자까지 적을 수 있습니다.")
        String reasonText) {

    @Schema(hidden = true)
    @AssertTrue(message = "같은 티켓을 두 번 고를 수 없습니다.")
    public boolean isTicketsDistinct() {
        return ticketIds == null || new HashSet<>(ticketIds).size() == ticketIds.size();
    }

    @Schema(hidden = true)
    @AssertTrue(message = "사유를 적어 주세요.")
    public boolean isReasonWrittenWhenOther() {
        return reason != QrReissueReasonCode.OTHER || (reasonText != null && !reasonText.isBlank());
    }

    RequestQrReissueCommand toCommand(AccountRef account, long bookingId) {
        return new RequestQrReissueCommand(account, bookingId, ticketIds,
                new QrReissueReason(reason.toKind(), reason == QrReissueReasonCode.OTHER ? reasonText : null));
    }
}
