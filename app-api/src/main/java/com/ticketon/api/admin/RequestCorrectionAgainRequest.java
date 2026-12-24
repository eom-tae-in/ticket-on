package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.domain.policy.ProposedPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** 덜 고쳐진 곳의 다시 요청. */
@Schema(description = "수정 다시 요청")
public record RequestCorrectionAgainRequest(
        @Schema(description = "다시 요청할 내용", example = "공지에도 전화번호가 남아 있습니다.", requiredMode = REQUIRED)
        @FilledText(message = "다시 요청할 내용을 입력해 주세요.")
        @Size(max = ProposedPolicy.EVENT_CORRECTION_CONTENT_MAXIMUM_LENGTH, message = "요청 내용은 {max}자까지 적을 수 있습니다.")
        String content) {
}
