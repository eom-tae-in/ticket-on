package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import io.swagger.v3.oas.annotations.media.Schema;

/** 연기 · 장소 변경 반려. */
@Schema(description = "연기 · 장소 변경 반려")
public record RejectEventChangeRequest(
        @Schema(description = "반려 사유 — 주최자에게 메일로 그대로 전달된다", example = "새 날짜의 대관 확인서를 보내 주세요.", requiredMode = REQUIRED)
        @FilledText(message = "반려 사유를 입력해 주세요.")
        String reason) {
}
