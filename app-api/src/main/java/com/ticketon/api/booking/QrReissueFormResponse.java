package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * QR 재발행 신청 화면.
 *
 * @param bookingId     예매 건 id
 * @param bookingNumber 보이는 예매번호
 * @param eventTitle    행사 이름
 * @param tickets       QR이 있는 티켓
 */
@Schema(description = "QR 재발행 신청 화면")
public record QrReissueFormResponse(
        @Schema(description = "예매 건 id", example = "77", requiredMode = REQUIRED)
        long bookingId,

        @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
        String bookingNumber,

        @Schema(description = "행사 이름", example = "새벽의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @ArraySchema(arraySchema = @Schema(description = "QR이 있는 티켓. 취소됐거나 공연이 끝난 티켓은 없다", requiredMode = REQUIRED))
        List<QrReissueTicketResponse> tickets) {

    /** 취소됐거나 공연이 끝난 티켓은 신청할 것이 없어 뺀다. */
    static QrReissueFormResponse from(QrReissueTicketsResult result) {
        return new QrReissueFormResponse(result.bookingId(), result.bookingNumber(), result.eventTitle(), result.tickets().stream()
                .filter(ticket -> !ticket.cancelled() && !ticket.ended())
                .map(ticket -> new QrReissueTicketResponse(ticket.ticketId(), ticket.label(),
                        ticket.sessions().stream().map(TicketSessionResponse::from).toList(), ticket.requested()))
                .toList());
    }

    /**
     * 티켓 하나.
     *
     * @param ticketId  티켓 id
     * @param label     자리 표기
     * @param sessions  가리키는 회차
     * @param requested 이미 신청해 기다리는지
     */
    @Schema(description = "재발행을 신청할 티켓 하나")
    public record QrReissueTicketResponse(
            @Schema(description = "티켓 id", example = "501", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "자리 표기", example = "R석 4열 5번", requiredMode = REQUIRED)
            String label,

            @ArraySchema(arraySchema = @Schema(description = "가리키는 회차", requiredMode = REQUIRED))
            List<TicketSessionResponse> sessions,

            @Schema(description = "이미 신청해 처리를 기다리는지 — 다시 신청할 수 없다", requiredMode = REQUIRED)
            boolean requested) {
    }
}
