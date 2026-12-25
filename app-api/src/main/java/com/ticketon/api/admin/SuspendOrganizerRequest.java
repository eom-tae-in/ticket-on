package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.application.admin.port.in.SuspendOrganizerCommand;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.policy.QuantityPolicy;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import java.util.Set;

/** 주최자 정지 요청. */
@Schema(description = "주최자 정지")
public record SuspendOrganizerRequest(
        @Schema(description = "단계", requiredMode = REQUIRED)
        @NotNull(message = "정지 단계를 골라 주세요.")
        SuspensionStageCode stage,

        @Schema(description = "사유 — 운영진에게 메일로 그대로 전한다", example = "공연이 열리지 않았다는 신고를 확인하고 있습니다.", requiredMode = REQUIRED)
        @FilledText(message = "사유를 입력해 주세요.")
        @Size(max = QuantityPolicy.ADMIN_ACTION_REASON_MAXIMUM_LENGTH, message = "사유는 {max}자까지 적을 수 있습니다.")
        String reason,

        @ArraySchema(arraySchema = @Schema(description = "2단계에서 판매를 멈추고 3단계에서 환불할 행사", requiredMode = NOT_REQUIRED))
        Set<Long> eventIds,

        @Schema(description = "3 · 4단계에서 지난 회차도 환불할지. 적지 않으면 남은 회차만", requiredMode = NOT_REQUIRED)
        Boolean includingPast,

        @Schema(description = "3 · 4단계에서 확인하려고 적은 주최자명", example = "별빛기획", requiredMode = NOT_REQUIRED, nullable = true)
        String organizerName,

        @ArraySchema(arraySchema = @Schema(description = "4단계에서 함께 차단할 운영자. 소유자는 늘 차단한다", requiredMode = NOT_REQUIRED))
        Set<Long> accompliceStaffIds) {

    SuspendOrganizerCommand toCommand(AccountRef admin, long organizerId) {
        return new SuspendOrganizerCommand(admin, organizerId, stage.toStage(), reason, orEmpty(eventIds), Boolean.TRUE.equals(includingPast),
                organizerName, orEmpty(accompliceStaffIds));
    }

    private static Set<Long> orEmpty(Set<Long> ids) {
        return Optional.ofNullable(ids).orElse(Set.of());
    }
}
