package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.BookingPaymentResult;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 결제가 어디까지 왔는지.
 *
 * @param bookingId        예매 건 id
 * @param holdId           선점 id
 * @param publicAddress    행사 공개 주소
 * @param status           결제 상태
 * @param refundedForError 결제 오류로 전액 환불했는지
 * @param failureMessage   결제가 끝나지 않은 까닭
 * @param seatsHeld        자리를 잡고 있는지
 * @param secondsLeft      남은 시간(초)
 * @param change           예매 변경의 결제인지
 */
@Schema(description = "결제가 어디까지 왔는지")
public record BookingPaymentResponse(
        @Schema(description = "예매 건 id. 변경이면 바꾼 예매 건", example = "91", requiredMode = REQUIRED)
        long bookingId,

        @Schema(description = "선점 id — 다시 결제할 때 쓴다", example = "900", requiredMode = REQUIRED)
        long holdId,

        @Schema(description = "행사 공개 주소", example = "k3Jd8sLq2PzX", requiredMode = REQUIRED)
        String publicAddress,

        @Schema(description = "결제 상태", requiredMode = REQUIRED)
        BookingPaymentStatusCode status,

        @Schema(description = "승인은 났는데 자리를 확정하지 못해 전액 환불했는지 — true면 status가 무엇이든 예매되거나 바뀌지 않았다", requiredMode = REQUIRED)
        boolean refundedForError,

        @Schema(description = "결제가 끝나지 않은 까닭 — 그대로 보인다. 실패가 아니면 null", example = "카드 한도를 넘었습니다.", requiredMode = NOT_REQUIRED,
                nullable = true)
        String failureMessage,

        @Schema(description = "자리를 아직 잡고 있는지. 실패했을 때 true면 다시 결제할 수 있고, false면 좌석 선택부터 다시 한다", requiredMode = REQUIRED)
        boolean seatsHeld,

        @Schema(description = "서버 기준 남은 시간(초). 자리를 잡고 있지 않으면 0", example = "180", requiredMode = REQUIRED)
        long secondsLeft,

        @Schema(description = "예매 변경의 결제인지 — 완료 화면이 다르다", requiredMode = REQUIRED)
        boolean change) {

    static BookingPaymentResponse from(BookingPaymentResult result) {
        return new BookingPaymentResponse(result.bookingId(), result.holdId(), result.publicAddress(),
                BookingPaymentStatusCode.from(result.status()), result.refundedForError(), result.failureMessage(), result.seatsHeld(), result.secondsLeft(),
                result.change());
    }
}
