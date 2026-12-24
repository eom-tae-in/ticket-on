package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.booking.CancellationFormResponse.CancellationChoiceResponse;
import com.ticketon.application.admin.port.in.CancellationInquiryReviewResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.booking.CancellationInquiry;
import com.ticketon.domain.booking.CancellationInquiryStatus;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/** 대신 취소 문의 처리 화면({@link CancellationInquiryReviewResult}). */
@Schema(description = "대신 취소 문의 처리 화면")
public record CancellationInquiryResponse(
        @Schema(description = "문의 id", requiredMode = REQUIRED)
        long inquiryId,

        @Schema(description = "상태", requiredMode = REQUIRED)
        CancellationInquiryStatusCode status,

        @Schema(description = "문의 메일이 도착한 시각 — 환불을 셈하는 기준", requiredMode = REQUIRED)
        OffsetDateTime inquiredAt,

        @Schema(description = "관객이 겪었다고 한 오류", example = "23:50에 취소를 눌렀는데 오류가 났습니다.", requiredMode = REQUIRED)
        String errorDescription,

        @Schema(description = "반려했으면 그 까닭. 아니면 null", nullable = true)
        String rejectionReason,

        @Schema(description = "처리한 시각. 기다리는 중이면 null", nullable = true)
        OffsetDateTime closedAt,

        @Schema(description = "예매 건", requiredMode = REQUIRED)
        AdminBookingResponse booking,

        @ArraySchema(arraySchema = @Schema(description = "취소를 고를 것 — 환불은 문의한 시각의 규정대로다. 처리한 문의면 비어 있다", requiredMode = REQUIRED))
        List<CancellationChoiceResponse> choices) {

    static CancellationInquiryResponse from(CancellationInquiryReviewResult result) {
        CancellationInquiry inquiry = result.inquiry();
        long inquiryId = inquiry.id().orElseThrow();
        boolean waiting = inquiry.status() == CancellationInquiryStatus.WAITING;
        return new CancellationInquiryResponse(inquiryId, CancellationInquiryStatusCode.from(inquiry.status()), korean(inquiry.inquiredAt()),
                inquiry.errorDescription(), inquiry.rejectionReason().orElse(null),
                inquiry.closedAt().map(CancellationInquiryResponse::korean).orElse(null),
                AdminBookingResponse.of(result.booking(), result.audienceEmail(), waiting ? inquiryId : null),
                result.choices().stream().map(CancellationChoiceResponse::from).toList());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 문의의 상태. */
    @Schema(description = "WAITING 확인 전, CANCELLED 대신 취소함, REJECTED 반려함")
    public enum CancellationInquiryStatusCode {
        WAITING, CANCELLED, REJECTED;

        static CancellationInquiryStatusCode from(CancellationInquiryStatus status) {
            return switch (status) {
                case WAITING -> WAITING;
                case CANCELLED -> CANCELLED;
                case REJECTED -> REJECTED;
            };
        }
    }
}
