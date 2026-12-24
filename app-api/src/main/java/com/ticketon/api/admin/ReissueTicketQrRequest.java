package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.admin.port.in.ReissueTicketQrCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.HashSet;
import java.util.List;

/**
 * QR 재발행.
 *
 * @param ticketIds 재발행할 티켓
 */
@Schema(description = "QR 재발행")
public record ReissueTicketQrRequest(
        @ArraySchema(arraySchema = @Schema(description = "재발행할 티켓 id — 신청한 것 가운데 하나 이상", requiredMode = REQUIRED))
        @NotEmpty(message = "재발행할 티켓을 골라 주세요.")
        List<@NotNull(message = "형식이 올바르지 않습니다.") Long> ticketIds) {

    ReissueTicketQrCommand toCommand(AccountRef admin, long requestId) {
        return new ReissueTicketQrCommand(admin, requestId, new HashSet<>(ticketIds));
    }
}
