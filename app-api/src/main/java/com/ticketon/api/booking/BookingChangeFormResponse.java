package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.booking.CancellationFormResponse.TicketRefundResponse;
import com.ticketon.api.event.PublicEventResponse.PublicSession;
import com.ticketon.application.booking.port.in.BookingChangeFormResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 예매 변경의 첫 화면.
 *
 * @param bookingId     예매 건 id
 * @param bookingNumber 보이는 예매번호
 * @param eventTitle    행사 이름
 * @param publicAddress 행사 공개 주소
 * @param tickets       취소되지 않은 티켓
 * @param sessions      옮길 수 있는 회차
 */
@Schema(description = "예매 변경의 첫 화면")
public record BookingChangeFormResponse(
        @Schema(description = "예매 건 id", example = "77", requiredMode = REQUIRED)
        long bookingId,

        @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
        String bookingNumber,

        @Schema(description = "행사 이름", example = "새벽의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "행사 공개 주소", example = "k3f9x2", requiredMode = REQUIRED)
        String publicAddress,

        @ArraySchema(arraySchema = @Schema(description = "취소되지 않은 티켓", requiredMode = REQUIRED))
        List<ChangeableTicketResponse> tickets,

        @ArraySchema(arraySchema = @Schema(description = "지금 예매할 수 있는 회차. 판매가 멈췄으면 비어 있다", requiredMode = REQUIRED))
        List<PublicSession> sessions) {

    static BookingChangeFormResponse from(BookingChangeFormResult result) {
        return new BookingChangeFormResponse(result.bookingId(), result.bookingNumber(), result.eventTitle(), result.publicAddress(),
                result.tickets().stream().map(ChangeableTicketResponse::from).toList(),
                result.sessions().stream().map(PublicSession::from).toList());
    }

    /**
     * 티켓 하나.
     *
     * @param ticketId       티켓 id
     * @param label          자리 표기
     * @param sessions       가리키는 회차
     * @param refund         지금 바꾸면 돌려받는 돈
     * @param refusalMessage 바꿀 수 없는 까닭
     */
    @Schema(description = "바꿀 수 있는 티켓 하나")
    public record ChangeableTicketResponse(
            @Schema(description = "티켓 id", example = "501", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "자리 표기", example = "R석 4열 5번", requiredMode = REQUIRED)
            String label,

            @ArraySchema(arraySchema = @Schema(description = "가리키는 회차", requiredMode = REQUIRED))
            List<TicketSessionResponse> sessions,

            @Schema(description = "지금 바꾸면 돌려받는 돈. 바꿀 수 없으면 없다", nullable = true)
            TicketRefundResponse refund,

            @Schema(description = "바꿀 수 없는 까닭. 바꿀 수 있으면 없다", example = "현재 판매가 중단되어 변경할 수 없습니다. 취소는 가능합니다.", nullable = true)
            String refusalMessage) {

        static ChangeableTicketResponse from(BookingChangeFormResult.ChangeableTicket ticket) {
            return new ChangeableTicketResponse(ticket.ticketId(), ticket.label(), ticket.sessions().stream().map(TicketSessionResponse::from).toList(),
                    ticket.refund() == null ? null : TicketRefundResponse.from(ticket.refund()), ticket.refusalMessage());
        }
    }
}
