package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.CancelTicketsResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 취소한 결과.
 *
 * @param bookings 취소한 예매 건
 */
@Schema(description = "취소한 결과")
public record CancelTicketsResponse(
        @ArraySchema(arraySchema = @Schema(description = "취소한 예매 건 — 환불은 건별로 나간다", requiredMode = REQUIRED))
        List<CancelledBookingResponse> bookings) {

    /**
     * 예매 건 하나에서 취소한 것.
     *
     * @param bookingId     예매 건 id
     * @param bookingNumber 보이는 예매번호
     * @param ticketCount   취소한 매수
     * @param refundAmount  환불액(원)
     * @param compensation  배상액(원)
     */
    @Schema(description = "예매 건 하나에서 취소한 것")
    public record CancelledBookingResponse(
            @Schema(description = "예매 건 id", example = "77", requiredMode = REQUIRED)
            long bookingId,

            @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
            String bookingNumber,

            @Schema(description = "취소한 매수", example = "2", requiredMode = REQUIRED)
            int ticketCount,

            @Schema(description = "환불액(원)", example = "88000", requiredMode = REQUIRED)
            long refundAmount,
            @Schema(description = "배상액(원) — 출연자가 바뀐 표를 취소했을 때만 있고, 아니면 0이다", example = "0", requiredMode = REQUIRED)
            long compensation) {
    }

    static CancelTicketsResponse from(CancelTicketsResult result) {
        return new CancelTicketsResponse(result.bookings().stream()
                .map(booking -> new CancelledBookingResponse(booking.bookingId(), booking.bookingNumber(), booking.ticketCount(),
                        booking.refundAmount(), booking.compensation()))
                .toList());
    }
}
