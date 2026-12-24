package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.application.admin.port.in.RejectQrReissueCommand;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.organizer.RejectionReason;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * QR 재발행 반려.
 *
 * @param reason 반려 사유
 */
@Schema(description = "QR 재발행 반려")
public record RejectQrReissueRequest(
        @Schema(description = "반려 사유 — 관객에게 메일로 그대로 전달된다", example = "유출된 정황을 확인할 수 없습니다.", requiredMode = REQUIRED)
        @FilledText(message = "반려 사유를 입력해 주세요.")
        String reason) {

    RejectQrReissueCommand toCommand(AccountRef admin, long requestId) {
        return new RejectQrReissueCommand(admin, requestId, RejectionReason.of(reason));
    }
}
