package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.admin.port.in.GetChangeToConfirmUseCase.ChangeToConfirm;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.OffsetDateTime;

/** 관리자가 뒤에 확인하는 변경 한 건({@link ChangeToConfirm}). */
@Schema(description = "관리자가 뒤에 확인하는 주최자명 변경 또는 소유자 변경")
public record ChangeToConfirmResponse(
        @Schema(description = "주최자 id", example = "3", requiredMode = REQUIRED)
        long organizerId,
        @Schema(description = "지금 주최자명", example = "늦여름", requiredMode = REQUIRED)
        String organizerName,
        @Schema(description = "바꾸기 전 이름 또는 넘긴 소유자의 닉네임", example = "늦여름 기획단", requiredMode = REQUIRED)
        String before,
        @Schema(description = "바꾼 이름 또는 받은 소유자의 닉네임", example = "늦여름", requiredMode = REQUIRED)
        String after,
        @Schema(description = "바꾼 사람의 닉네임", example = "느린오후", requiredMode = REQUIRED)
        String changedBy,
        @Schema(description = "바꾼 일시 — 한국 시각(+09:00)", example = "2026-03-11T13:15:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime changedAt,
        @Schema(description = "관리자가 확인한 일시. 확인 전이면 없다", requiredMode = NOT_REQUIRED)
        OffsetDateTime confirmedAt) {

    static ChangeToConfirmResponse from(ChangeToConfirm change) {
        return new ChangeToConfirmResponse(change.organizerId(), change.organizerName(), change.before(), change.after(), change.changedBy(),
                koreanTime(change.changedAt()), change.confirmedAt() == null ? null : koreanTime(change.confirmedAt()));
    }

    private static OffsetDateTime koreanTime(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }
}
