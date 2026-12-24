package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.HeldTicketResult;
import com.ticketon.application.booking.port.in.SeatHoldResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 고르고 있는 좌석 · 매수 — 화면 아래의 선택 목록과 합계, 위의 타이머.
 *
 * @param holdId                         다음 요청에 쓸 id
 * @param sessionIds                     고른 회차
 * @param bundleProductId                묶음권 상품
 * @param inPayment                      결제창을 열었는지
 * @param secondsLeft                    남은 시간(초)
 * @param maxTickets                     담을 수 있는 매수
 * @param tickets                        담긴 티켓
 * @param totalPrice                     합계(원)
 * @param awaitsRegularPriceConfirmation 정가로 진행할지 물어야 하는지
 * @param changedBookingId               변경이면 바꿀 티켓이 든 예매 건
 */
@Schema(description = "고르고 있는 좌석 · 매수")
public record SeatHoldResponse(
        @Schema(description = "다음 요청에 쓸 id", example = "900", requiredMode = REQUIRED)
        long holdId,

        @ArraySchema(arraySchema = @Schema(description = "고른 회차", example = "[101]", requiredMode = REQUIRED))
        List<Long> sessionIds,

        @Schema(description = "묶음권 상품 id. 묶음권이 아니면 null", example = "5", requiredMode = NOT_REQUIRED, nullable = true)
        Long bundleProductId,

        @Schema(description = "결제창을 열었는지 — 그동안 좌석 · 매수를 바꿀 수 없다", requiredMode = REQUIRED)
        boolean inPayment,

        @Schema(description = "서버 기준 남은 시간(초). 2분 남으면 눈에 띄게 바꾼다", example = "598", requiredMode = REQUIRED)
        long secondsLeft,

        @Schema(description = "고를 수 있는 매수 — 1회 선택 매수. 변경이면 바꿀 장수이고 꼭 그만큼 골라야 한다", example = "4", requiredMode = REQUIRED)
        int maxTickets,

        @ArraySchema(arraySchema = @Schema(description = "담긴 티켓 — 담은 차례. 장마다 가격이 다를 수 있다", requiredMode = REQUIRED))
        List<HeldTicketResponse> tickets,

        @Schema(description = "합계(원) — 쿠폰을 넣기 전", example = "70000", requiredMode = REQUIRED)
        long totalPrice,

        @Schema(description = "\"조기예매가 방금 마감되었습니다. 정가로 진행하시겠습니까?\"를 물어야 하는지 — 답하기 전에는 결제로 갈 수 없다",
                requiredMode = REQUIRED)
        boolean awaitsRegularPriceConfirmation,

        @Schema(description = "변경이면 바꿀 티켓이 든 예매 건 id — 다 고르면 결제 화면 대신 변경 확정 화면으로 간다. 새 예매면 null", example = "77",
                requiredMode = NOT_REQUIRED, nullable = true)
        Long changedBookingId) {

    static SeatHoldResponse from(SeatHoldResult result) {
        return new SeatHoldResponse(result.holdId(), result.sessionIds(), result.bundleProductId(), result.inPayment(), result.secondsLeft(),
                result.maxTickets(), result.tickets().stream().map(HeldTicketResponse::from).toList(), result.totalPrice(),
                result.awaitsRegularPriceConfirmation(), result.changedBookingId());
    }

    /**
     * 담긴 티켓 한 장. 좌석 번호는 싣지 않는다.
     *
     * @param zoneId                         구역
     * @param seatId                         좌석
     * @param regularPrice                   정가(원)
     * @param price                          지금 낼 가격(원)
     * @param awaitsRegularPriceConfirmation 정가로 진행할지 답을 기다리는지
     */
    @Schema(description = "담긴 티켓 한 장")
    public record HeldTicketResponse(
            @Schema(description = "구역 id", example = "31", requiredMode = REQUIRED)
            long zoneId,

            @Schema(description = "좌석 id. 수량형 · 묶음권이면 null", example = "10001", requiredMode = NOT_REQUIRED, nullable = true)
            Long seatId,

            @Schema(description = "정가(원)", example = "50000", requiredMode = REQUIRED)
            long regularPrice,

            @Schema(description = "지금 낼 가격(원) — 조기예매를 받았으면 그 가격", example = "35000", requiredMode = REQUIRED)
            long price,

            @Schema(description = "정가로 진행할지 답을 기다리는지", requiredMode = REQUIRED)
            boolean awaitsRegularPriceConfirmation) {

        static HeldTicketResponse from(HeldTicketResult result) {
            return new HeldTicketResponse(result.zoneId(), result.seatId(), result.regularPrice(), result.price(),
                    result.awaitsRegularPriceConfirmation());
        }
    }
}
