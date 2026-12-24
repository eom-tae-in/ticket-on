package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.TicketQrResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 산 사람이 보는 티켓.
 *
 * @param bookingId      예매 건 id
 * @param tickets        QR을 보일 수 있는 티켓
 * @param transferNotice 양도 고지
 */
@Schema(description = "산 사람이 보는 티켓")
public record TicketQrResponse(
        @Schema(description = "예매 건 id", example = "31", requiredMode = REQUIRED)
        long bookingId,

        @ArraySchema(arraySchema = @Schema(description = "같은 예매 건에서 QR을 보일 수 있는 티켓 — 순번 순. 연 티켓이 들어 있다", requiredMode = REQUIRED))
        List<QrResponse> tickets,

        @Schema(description = "양도 고지", requiredMode = REQUIRED)
        String transferNotice) {

    static TicketQrResponse from(TicketQrResult result) {
        return new TicketQrResponse(result.bookingId(), result.tickets().stream().map(QrResponse::from).toList(), result.transferNotice());
    }

    /**
     * QR 한 장.
     *
     * @param ticketId 티켓 id
     * @param qrKey    QR 열쇠
     * @param face     티켓 화면
     */
    @Schema(description = "QR 한 장")
    public record QrResponse(
            @Schema(description = "티켓 id", example = "77", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "QR 열쇠 — QR에 담을 값이고 공유 링크 주소이기도 하다", requiredMode = REQUIRED)
            String qrKey,

            @Schema(description = "티켓 화면", requiredMode = REQUIRED)
            TicketFaceResponse face) {

        static QrResponse from(TicketQrResult.TicketQr ticket) {
            return new QrResponse(ticket.ticketId(), ticket.qrKey(), TicketFaceResponse.from(ticket.face()));
        }
    }
}
