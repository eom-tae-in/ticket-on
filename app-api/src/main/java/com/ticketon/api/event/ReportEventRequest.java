package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.policy.ProposedPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 행사 신고. */
@Schema(description = "행사 신고")
public record ReportEventRequest(
        @Schema(description = "무엇이 문제인지", requiredMode = REQUIRED)
        @NotNull(message = "무엇이 문제인지 골라 주세요.")
        EventReportReasonCode reason,

        @Schema(description = "직접 적은 내용. 없어도 된다", example = "주연이 바뀌었는데 안내가 없습니다", nullable = true)
        @Size(max = ProposedPolicy.EVENT_REPORT_CONTENT_MAXIMUM_LENGTH, message = "내용은 {max}자까지 적을 수 있습니다.")
        String content) {
}
