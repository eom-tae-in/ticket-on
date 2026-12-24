package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.CancellationFormResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 예매 취소 화면.
 *
 * @param eventTitle 행사 이름
 * @param bookings   취소되지 않은 티켓이 있는 예매 건
 */
@Schema(description = "예매 취소 화면")
public record CancellationFormResponse(
        @Schema(description = "행사 이름", example = "새벽의 끝", requiredMode = REQUIRED)
        String eventTitle,

        @ArraySchema(arraySchema = @Schema(description = "취소되지 않은 티켓이 있는 예매 건 — 먼저 예매한 차례", requiredMode = REQUIRED))
        List<CancellableBookingResponse> bookings) {

    /**
     * 예매 건 하나.
     *
     * @param bookingId     예매 건 id
     * @param bookingNumber 보이는 예매번호
     * @param bookedAt      예매한 시각
     * @param bundleName    묶음권 이름
     * @param choices       고를 것
     */
    @Schema(description = "취소할 수 있는 예매 건")
    public record CancellableBookingResponse(
            @Schema(description = "예매 건 id", example = "77", requiredMode = REQUIRED)
            long bookingId,

            @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
            String bookingNumber,

            @Schema(description = "예매한 시각", example = "2027-03-01T20:05:00+09:00", requiredMode = REQUIRED)
            OffsetDateTime bookedAt,

            @Schema(description = "묶음권 이름. 묶음권이 아니면 없다", example = "2일권", nullable = true)
            String bundleName,

            @ArraySchema(arraySchema = @Schema(description = "고를 것", requiredMode = REQUIRED))
            List<CancellationChoiceResponse> choices) {
    }

    /**
     * 고를 것 하나.
     *
     * @param ticketId       취소를 요청할 때 넘길 티켓 id
     * @param label          "R석 4열 5번" 또는 구역 이름
     * @param byQuantity     매수로 고르는지
     * @param sessions       가리키는 회차
     * @param tickets        취소할 수 있는 티켓의 환불
     * @param refusalMessage 취소할 수 없는 까닭
     * @param performerChanges 산 뒤 알린 출연자 변경
     */
    @Schema(description = "취소할 것 — 좌석 하나, 또는 같은 구역의 수량 티켓 전부")
    public record CancellationChoiceResponse(
            @Schema(description = "취소를 요청할 때 넘길 티켓 id", example = "501", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "\"R석 4열 5번\", 수량형이면 구역 이름", example = "R석 4열 5번", requiredMode = REQUIRED)
            String label,

            @Schema(description = "매수로 고르는지", requiredMode = REQUIRED)
            boolean byQuantity,

            @ArraySchema(arraySchema = @Schema(description = "가리키는 회차", requiredMode = REQUIRED))
            List<TicketSessionResponse> sessions,

            @ArraySchema(arraySchema = @Schema(description = "취소할 수 있는 티켓의 환불 — 금액이 높은 것부터, 매수를 고르면 앞에서부터 취소된다. 취소할 수 없으면 비어 있다",
                    requiredMode = REQUIRED))
            List<TicketRefundResponse> tickets,

            @Schema(description = "취소할 수 없는 까닭. 취소할 수 있으면 없다", example = "취소할 수 있는 기간이 지났습니다.", nullable = true)
            String refusalMessage,
            @ArraySchema(arraySchema = @Schema(description = "이 표를 산 뒤 알린 출연자 변경 — 있으면 공제가 없고 10%를 배상한다. 없으면 비어 있다",
                    requiredMode = REQUIRED))
            List<String> performerChanges) {

        /** 관리자의 대신 취소 화면도 같은 것을 고른다. */
        public static CancellationChoiceResponse from(CancellationFormResult.Choice choice) {
            return new CancellationChoiceResponse(choice.ticketId(), choice.label(), choice.byQuantity(),
                    choice.sessions().stream().map(TicketSessionResponse::from).toList(),
                    choice.tickets().stream().map(TicketRefundResponse::from).toList(), choice.refusalMessage(), choice.performerChanges());
        }
    }

    /**
     * 티켓 한 장의 환불.
     *
     * @param paidAmount            결제 금액(원)
     * @param alreadyRefundedAmount 이미 돌려받은 금액(원)
     * @param discountKind          적용된 할인
     * @param viewingDate           공제율을 정한 관람일
     * @param daysBefore            그날까지 남은 날
     * @param deductionRate         공제율(%)
     * @param deduction             공제액(원)
     * @param deductionExempt       공제가 면제된 티켓인지
     * @param refundAmount          환불액(원)
     * @param compensation          배상액(원)
     */
    @Schema(description = "티켓 한 장을 지금 취소할 때의 환불")
    public record TicketRefundResponse(
            @Schema(description = "결제 금액(원)", example = "40000", requiredMode = REQUIRED)
            long paidAmount,

            @Schema(description = "이미 돌려받은 금액(원)", example = "0", requiredMode = REQUIRED)
            long alreadyRefundedAmount,

            @Schema(description = "적용된 할인", requiredMode = REQUIRED)
            DiscountKindCode discountKind,

            @Schema(description = "공제율을 정한 관람일", example = "2027-03-15", requiredMode = REQUIRED)
            LocalDate viewingDate,

            @Schema(description = "그날까지 남은 날. 당일이면 0", example = "5", requiredMode = REQUIRED)
            long daysBefore,

            @Schema(description = "공제율(%)", example = "10", requiredMode = REQUIRED)
            int deductionRate,

            @Schema(description = "공제액(원)", example = "4000", requiredMode = REQUIRED)
            long deduction,

            @Schema(description = "주최자 사정으로 공제가 면제된 티켓인지", requiredMode = REQUIRED)
            boolean deductionExempt,

            @Schema(description = "환불액(원). 배상은 들어 있지 않다", example = "36000", requiredMode = REQUIRED)
            long refundAmount,

            @Schema(description = "배상액(원)", example = "0", requiredMode = REQUIRED)
            long compensation) {

        static TicketRefundResponse from(CancellationFormResult.TicketRefundLine line) {
            return new TicketRefundResponse(line.paidAmount(), line.alreadyRefundedAmount(), DiscountKindCode.from(line.discountKind()),
                    line.viewingDate(), line.daysBefore(), line.deductionRate(), line.deduction(), line.deductionExempt(), line.refundAmount(),
                    line.compensation());
        }
    }

    static CancellationFormResponse from(CancellationFormResult result) {
        return new CancellationFormResponse(result.eventTitle(), result.bookings().stream()
                .map(booking -> new CancellableBookingResponse(booking.bookingId(), booking.bookingNumber(),
                        booking.bookedAt().atZone(KoreanTime.ZONE).toOffsetDateTime(), booking.bundleName(),
                        booking.choices().stream().map(CancellationChoiceResponse::from).toList()))
                .toList());
    }
}
