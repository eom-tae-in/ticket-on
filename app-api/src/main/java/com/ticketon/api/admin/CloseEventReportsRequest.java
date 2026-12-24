package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.event.EventReportStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** 신고 닫기. */
@Schema(description = "신고 닫기")
public record CloseEventReportsRequest(
        @Schema(description = "결과 — 신고자에게 이 한 줄만 간다", requiredMode = REQUIRED)
        @NotNull(message = "처리 결과를 골라 주세요.")
        EventReportResultCode result) {

    /** 신고 처리 결과의 API 이름. */
    public enum EventReportResultCode {

        /** 조치했습니다. */
        ACTION_TAKEN(EventReportStatus.ACTION_TAKEN),

        /** 문제를 찾지 못했습니다. */
        NO_PROBLEM_FOUND(EventReportStatus.NO_PROBLEM_FOUND);

        private final EventReportStatus status;

        EventReportResultCode(EventReportStatus status) {
            this.status = status;
        }

        EventReportStatus toStatus() {
            return status;
        }
    }
}
