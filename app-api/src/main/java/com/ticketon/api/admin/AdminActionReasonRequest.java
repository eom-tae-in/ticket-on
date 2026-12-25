package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.domain.policy.QuantityPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** 관리자가 조치하며 적는 사유 하나. */
@Schema(description = "관리자 조치의 사유")
public record AdminActionReasonRequest(
        @Schema(description = "사유 — 받는 사람에게 메일로 그대로 전한다", example = "소개에 다른 사람의 전화번호가 있습니다.", requiredMode = REQUIRED)
        @FilledText(message = "사유를 입력해 주세요.")
        @Size(max = QuantityPolicy.ADMIN_ACTION_REASON_MAXIMUM_LENGTH, message = "사유는 {max}자까지 적을 수 있습니다.")
        String reason) {
}
