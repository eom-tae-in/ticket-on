package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.booking.TicketSessionResponse;
import com.ticketon.application.booking.port.in.BookingForAdminResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/** 관리자가 보는 예매 건({@link BookingForAdminResult}). */
@Schema(description = "관리자가 보는 예매 건")
public record AdminBookingResponse(
        @Schema(description = "예매 건 id", requiredMode = REQUIRED)
        long bookingId,

        @Schema(description = "보이는 예매번호", example = "...0134", requiredMode = REQUIRED)
        String bookingNumber,

        @Schema(description = "행사 이름", example = "여름의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "예매자 이메일. 탈퇴했으면 null", nullable = true)
        String audienceEmail,

        @Schema(description = "예매한 시각", requiredMode = REQUIRED)
        OffsetDateTime bookedAt,

        @Schema(description = "결제한 금액(원)", example = "80000", requiredMode = REQUIRED)
        long paidAmount,

        @Schema(description = "묶음권 이름. 묶음권이 아니면 null", nullable = true)
        String bundleName,

        @ArraySchema(arraySchema = @Schema(description = "티켓", requiredMode = REQUIRED))
        List<AdminTicketItem> tickets,

        @Schema(description = "처리하지 않은 대신 취소 문의의 id. 없으면 null", nullable = true)
        Long waitingInquiryId) {

    static AdminBookingResponse of(BookingForAdminResult booking, String audienceEmail, Long waitingInquiryId) {
        return new AdminBookingResponse(booking.bookingId(), booking.bookingNumber(), booking.eventTitle(), audienceEmail,
                booking.bookedAt().atZone(KoreanTime.ZONE).toOffsetDateTime(), booking.paidAmount(), booking.bundleName(),
                booking.tickets().stream().map(ticket -> new AdminTicketItem(ticket.ticketId(), ticket.label(),
                        ticket.sessions().stream().map(TicketSessionResponse::from).toList(), ticket.paidAmount(), ticket.cancellationReason()))
                        .toList(), waitingInquiryId);
    }

    /** 티켓 한 장. */
    @Schema(description = "관리자가 보는 티켓 한 장")
    public record AdminTicketItem(
            @Schema(description = "티켓 id", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "자리", example = "R석 5열 2번", requiredMode = REQUIRED)
            String label,

            @ArraySchema(arraySchema = @Schema(description = "가리키는 회차", requiredMode = REQUIRED))
            List<TicketSessionResponse> sessions,

            @Schema(description = "이 티켓에 낸 금액(원)", example = "40000", requiredMode = REQUIRED)
            long paidAmount,

            @Schema(description = "취소됐으면 그 사유. 아니면 null", example = "관객 취소", nullable = true)
            String cancellationReason) {
    }
}
