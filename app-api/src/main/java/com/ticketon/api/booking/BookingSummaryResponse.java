package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.BookingSummaryResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 예매 완료 화면.
 *
 * @param bookingId         예매 건 id
 * @param bookingNumber     보이는 예매번호
 * @param eventTitle        행사 이름
 * @param venueName         장소 이름
 * @param sessions          회차 — 날짜 순
 * @param ticketLabels      티켓 표기
 * @param firstTicketId     첫 티켓 id — 티켓 보기가 여는 티켓
 * @param paidAmount        결제한 금액(원)
 * @param bookerPhoneNumber 예매 확인 문자를 보낸 번호. 가운데를 가린다
 * @param refundedForError  자리를 확정하지 못해 전액 환불했는지
 */
@Schema(description = "예매 완료 화면")
public record BookingSummaryResponse(
        @Schema(description = "예매 건 id", example = "31", requiredMode = REQUIRED)
        long bookingId,

        @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
        String bookingNumber,

        @Schema(description = "행사 이름", example = "봄밤의 낭독극", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "장소 이름", example = "대학로 소극장 늘봄", requiredMode = REQUIRED)
        String venueName,

        @ArraySchema(arraySchema = @Schema(description = "회차 — 날짜 순", requiredMode = REQUIRED))
        List<TicketSessionResponse> sessions,

        @ArraySchema(arraySchema = @Schema(description = "티켓 표기", requiredMode = REQUIRED))
        List<String> ticketLabels,

        @Schema(description = "첫 티켓 id — 티켓 보기가 여는 티켓", example = "77", requiredMode = REQUIRED)
        long firstTicketId,

        @Schema(description = "결제한 금액(원)", example = "80000", requiredMode = REQUIRED)
        long paidAmount,

        @Schema(description = "예매 확인 문자를 보낸 번호. 가운데를 가린다", example = "010-****-5678", requiredMode = REQUIRED)
        String bookerPhoneNumber,

        @Schema(description = "자리를 확정하지 못해 전액 환불했는지", requiredMode = REQUIRED)
        boolean refundedForError) {

    static BookingSummaryResponse from(BookingSummaryResult result) {
        return new BookingSummaryResponse(result.bookingId(), result.bookingNumber(), result.eventTitle(), result.venueName(),
                result.sessions().stream().map(TicketSessionResponse::from).toList(), result.ticketLabels(), result.firstTicketId(),
                result.paidAmount(), result.bookerPhoneNumber(), result.refundedForError());
    }
}
