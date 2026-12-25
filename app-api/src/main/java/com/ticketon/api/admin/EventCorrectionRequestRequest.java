package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.EventCorrectionTargetCode;
import com.ticketon.api.validation.FilledText;
import com.ticketon.application.admin.port.in.RequestEventCorrectionCommand;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.policy.QuantityPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Optional;

/** 주최자에게 보내는 수정 요청. */
@Schema(description = "수정 요청")
public record EventCorrectionRequestRequest(
        @Schema(description = "고칠 곳", requiredMode = REQUIRED)
        @NotNull(message = "고칠 곳을 골라 주세요.")
        EventCorrectionTargetCode target,

        @Schema(description = "요청 내용 — 주최자에게 그대로 전한다", example = "소개에 적힌 개인 전화번호를 지워 주세요.", requiredMode = REQUIRED)
        @FilledText(message = "요청 내용을 입력해 주세요.")
        @Size(max = QuantityPolicy.EVENT_CORRECTION_CONTENT_MAXIMUM_LENGTH, message = "요청 내용은 {max}자까지 적을 수 있습니다.")
        String content,

        @Schema(description = "기한 — 그날까지. 비우면 3일 뒤", example = "2027-03-14", nullable = true)
        LocalDate dueDate) {

    RequestEventCorrectionCommand toCommand(AccountRef admin, long eventId) {
        return new RequestEventCorrectionCommand(admin, eventId, target.toTarget(), content, Optional.ofNullable(dueDate));
    }
}
