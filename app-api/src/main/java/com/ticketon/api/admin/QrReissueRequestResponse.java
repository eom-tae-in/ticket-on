package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.admin.port.in.QrReissueRequestResult;
import com.ticketon.application.booking.port.in.TicketSessionResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * QR 재발행 처리 화면.
 *
 * @param requestId       신청 id
 * @param status          상태
 * @param bookingNumber   보이는 예매번호
 * @param eventTitle      행사 이름
 * @param reason          신청 사유
 * @param requestedAt     신청한 시각
 * @param tickets         신청한 티켓
 * @param reviewedAt      처리한 시각
 * @param rejectionReason 반려 사유
 */
@Schema(description = "QR 재발행 처리 화면")
public record QrReissueRequestResponse(
        @Schema(description = "신청 id", example = "12", requiredMode = REQUIRED)
        long requestId,

        @Schema(description = "상태", requiredMode = REQUIRED)
        QrReissueStatusCode status,

        @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
        String bookingNumber,

        @Schema(description = "행사 이름", example = "여름의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "신청 사유 — 기타면 관객이 직접 적은 글", example = "티켓이 외부에 유출됨", requiredMode = REQUIRED)
        String reason,

        @Schema(description = "신청한 시각", example = "2027-03-12T21:10:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime requestedAt,

        @ArraySchema(arraySchema = @Schema(description = "신청한 티켓", requiredMode = REQUIRED))
        List<RequestedTicketResponse> tickets,

        @Schema(description = "처리한 시각. 기다리는 중이면 없다", example = "2027-03-13T10:00:00+09:00", nullable = true)
        OffsetDateTime reviewedAt,

        @Schema(description = "반려 사유. 반려가 아니면 없다", nullable = true)
        String rejectionReason) {

    static QrReissueRequestResponse from(QrReissueRequestResult result) {
        return new QrReissueRequestResponse(result.requestId(), QrReissueStatusCode.from(result.status()), result.bookingNumber(),
                result.eventTitle(), result.reason(), result.requestedAt().atZone(KoreanTime.ZONE).toOffsetDateTime(),
                result.tickets().stream().map(RequestedTicketResponse::from).toList(),
                result.reviewedAt() == null ? null : result.reviewedAt().atZone(KoreanTime.ZONE).toOffsetDateTime(), result.rejectionReason());
    }

    /**
     * 신청한 티켓 하나.
     *
     * @param ticketId  티켓 id
     * @param label     자리 표기
     * @param sessions  가리키는 회차
     * @param cancelled 취소됐는지
     * @param reissued  열쇠를 바꿨는지
     */
    @Schema(description = "신청한 티켓 하나")
    public record RequestedTicketResponse(
            @Schema(description = "티켓 id", example = "501", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "자리 표기", example = "R석 4열 5번", requiredMode = REQUIRED)
            String label,

            @ArraySchema(arraySchema = @Schema(description = "가리키는 회차", requiredMode = REQUIRED))
            List<RequestedTicketSessionResponse> sessions,

            @Schema(description = "신청한 뒤 취소됐는지 — QR이 이미 무효라 재발행할 수 없다", requiredMode = REQUIRED)
            boolean cancelled,

            @Schema(description = "재발행했는지", requiredMode = REQUIRED)
            boolean reissued) {

        private static RequestedTicketResponse from(QrReissueRequestResult.RequestedTicket requested) {
            return new RequestedTicketResponse(requested.ticket().ticketId(), requested.ticket().label(),
                    requested.ticket().sessions().stream().map(RequestedTicketSessionResponse::from).toList(), requested.ticket().cancelled(),
                    requested.reissued());
        }
    }

    /**
     * 가리키는 회차.
     *
     * @param date      관람일
     * @param startTime 시작 시각
     */
    @Schema(description = "신청한 티켓이 가리키는 회차")
    public record RequestedTicketSessionResponse(
            @Schema(description = "관람일", example = "2027-03-15", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "시작 시각. 종일형이면 없다", example = "19:30", nullable = true)
            @JsonFormat(pattern = "HH:mm")
            LocalTime startTime) {

        private static RequestedTicketSessionResponse from(TicketSessionResult session) {
            return new RequestedTicketSessionResponse(session.date(), session.startTime());
        }
    }
}
