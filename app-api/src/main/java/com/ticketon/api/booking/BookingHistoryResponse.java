package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.BookingHistoryResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 내 예매 내역.
 *
 * @param upcoming 다가오는 예매 — 최근에 예매한 차례
 * @param past     지난 예매 — 공연이 모두 끝났거나 전부 취소된 카드
 */
@Schema(description = "내 예매 내역")
public record BookingHistoryResponse(
        @ArraySchema(arraySchema = @Schema(description = "다가오는 예매 — 최근에 예매한 차례", requiredMode = REQUIRED))
        List<EventCardResponse> upcoming,

        @ArraySchema(arraySchema = @Schema(description = "지난 예매 — 공연이 모두 끝났거나 전부 취소된 카드", requiredMode = REQUIRED))
        List<EventCardResponse> past) {

    static BookingHistoryResponse from(BookingHistoryResult result) {
        return new BookingHistoryResponse(result.upcoming().stream().map(EventCardResponse::from).toList(),
                result.past().stream().map(EventCardResponse::from).toList());
    }

    /**
     * 행사 하나의 예매 카드.
     *
     * @param publicAddress    행사 공개 주소
     * @param eventTitle       행사 이름
     * @param venueName        장소 이름
     * @param sessions         유효한 티켓이 가리키는 회차 — 날짜 순. 전부 취소됐으면 취소된 티켓의 회차
     * @param validTicketCount 유효한 티켓 수
     * @param bookings         예매 건 — 최근에 예매한 차례
     */
    @Schema(description = "행사 하나의 예매 카드")
    public record EventCardResponse(
            @Schema(description = "행사 공개 주소", example = "a1b2c3d4", requiredMode = REQUIRED)
            String publicAddress,

            @Schema(description = "행사 이름", example = "봄밤의 낭독극", requiredMode = REQUIRED)
            String eventTitle,

            @Schema(description = "장소 이름", example = "대학로 소극장 늘봄", requiredMode = REQUIRED)
            String venueName,

            @ArraySchema(arraySchema = @Schema(description = "유효한 티켓이 가리키는 회차 — 날짜 순. 전부 취소됐으면 취소된 티켓의 회차", requiredMode = REQUIRED))
            List<TicketSessionResponse> sessions,

            @Schema(description = "유효한 티켓 수", example = "2", requiredMode = REQUIRED)
            int validTicketCount,

            @ArraySchema(arraySchema = @Schema(description = "예매 건 — 최근에 예매한 차례", requiredMode = REQUIRED))
            List<BookingLineResponse> bookings) {

        static EventCardResponse from(BookingHistoryResult.EventCard card) {
            return new EventCardResponse(card.publicAddress(), card.eventTitle(), card.venueName(),
                    card.sessions().stream().map(TicketSessionResponse::from).toList(), card.validTicketCount(),
                    card.bookings().stream().map(BookingLineResponse::from).toList());
        }
    }

    /**
     * 예매 건 하나.
     *
     * @param bookingId     예매 건 id
     * @param bookingNumber 보이는 예매번호
     * @param bookedAt      예매한 시각
     * @param bundleName    묶음권 이름. 묶음권이 아니면 없다
     * @param tickets       티켓 — 유효한 것이 위, 취소된 것이 아래
     * @param netPaidAmount 실 결제액(원)
     */
    @Schema(description = "예매 건 하나")
    public record BookingLineResponse(
            @Schema(description = "예매 건 id", example = "31", requiredMode = REQUIRED)
            long bookingId,

            @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
            String bookingNumber,

            @Schema(description = "예매한 시각", requiredMode = REQUIRED)
            OffsetDateTime bookedAt,

            @Schema(description = "묶음권 이름. 묶음권이 아니면 없다", example = "3일권", nullable = true)
            String bundleName,

            @ArraySchema(arraySchema = @Schema(description = "티켓 — 유효한 것이 위, 취소된 것이 아래", requiredMode = REQUIRED))
            List<TicketLineResponse> tickets,

            @Schema(description = "실 결제액(원)", example = "80000", requiredMode = REQUIRED)
            long netPaidAmount) {

        static BookingLineResponse from(BookingHistoryResult.BookingLine line) {
            return new BookingLineResponse(line.bookingId(), line.bookingNumber(), line.bookedAt().atZone(KoreanTime.ZONE).toOffsetDateTime(),
                    line.bundleName(), line.tickets().stream().map(TicketLineResponse::from).toList(), line.netPaidAmount());
        }
    }

    /**
     * 티켓 한 줄.
     *
     * @param ticketId     티켓 id
     * @param label        티켓 표기
     * @param number       티켓 번호
     * @param price        산 가격(원)
     * @param discountKind 적용된 할인
     * @param status       상태
     * @param statusLabel  상태 문구. 취소됐으면 까닭이 붙는다
     * @param showsQr      QR과 공유 버튼을 보일지
     * @param sessions     가리키는 회차 — 날짜 순
     * @param forfeitedDays    묶음권에서 포기한 날 — 날짜 순
     * @param forfeitableDates 묶음권에서 출연자가 바뀌어 지금 포기할 수 있는 날 — 날짜 순
     */
    @Schema(description = "티켓 한 줄")
    public record TicketLineResponse(
            @Schema(description = "티켓 id", example = "77", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "티켓 표기", example = "R석 4열 5번", requiredMode = REQUIRED)
            String label,

            @Schema(description = "티켓 번호", example = "0091-1", requiredMode = REQUIRED)
            String number,

            @Schema(description = "산 가격(원)", example = "40000", requiredMode = REQUIRED)
            long price,

            @Schema(description = "적용된 할인", requiredMode = REQUIRED)
            DiscountKindCode discountKind,

            @Schema(description = "상태", requiredMode = REQUIRED)
            TicketDisplayStatusCode status,

            @Schema(description = "상태 문구. 취소됐으면 까닭이 붙는다", example = "취소됨 · 관객 취소", requiredMode = REQUIRED)
            String statusLabel,

            @Schema(description = "QR과 공유 버튼을 보일지", requiredMode = REQUIRED)
            boolean showsQr,

            @ArraySchema(arraySchema = @Schema(description = "가리키는 회차 — 날짜 순", requiredMode = REQUIRED))
            List<TicketSessionResponse> sessions,

            @ArraySchema(arraySchema = @Schema(description = "묶음권에서 포기한 날 — 날짜 순", requiredMode = REQUIRED))
            List<ForfeitedDayResponse> forfeitedDays,

            @ArraySchema(arraySchema = @Schema(description = "묶음권에서 출연자가 바뀌어 지금 포기할 수 있는 날 — 날짜 순", requiredMode = REQUIRED))
            List<LocalDate> forfeitableDates) {

        static TicketLineResponse from(BookingHistoryResult.TicketLine line) {
            return new TicketLineResponse(line.ticketId(), line.label(), line.number(), line.price(), DiscountKindCode.from(line.discountKind()),
                    TicketDisplayStatusCode.from(line.status()), line.statusLabel(), line.showsQr(),
                    line.sessions().stream().map(TicketSessionResponse::from).toList(),
                    line.forfeitedDays().stream()
                            .map(day -> new ForfeitedDayResponse(day.date(), day.refundAmount(), day.compensation())).toList(),
                    line.forfeitableDates());
        }
    }

    /**
     * 묶음권에서 포기한 하루.
     *
     * @param date         날짜
     * @param refundAmount 돌려받은 그날 몫(원)
     * @param compensation 배상액(원)
     */
    @Schema(description = "묶음권에서 포기한 하루")
    public record ForfeitedDayResponse(
            @Schema(description = "날짜", example = "2027-05-04", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "돌려받은 그날 몫(원)", example = "29833", requiredMode = REQUIRED)
            long refundAmount,

            @Schema(description = "배상액(원)", example = "2983", requiredMode = REQUIRED)
            long compensation) {
    }
}
