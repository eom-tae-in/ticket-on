package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.BookingFormResult;
import com.ticketon.application.booking.port.in.BookingFormResult.ConsentResult;
import com.ticketon.application.booking.port.in.BookingFormResult.PricedTicketResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 결제 화면.
 *
 * @param holdId            선점 id
 * @param secondsLeft       남은 시간(초)
 * @param tickets           고른 티켓
 * @param couponApplied     쿠폰이 쓰였는지
 * @param couponDiscount    쿠폰 할인 합계(원)
 * @param totalPrice        결제할 금액(원)
 * @param bookerName        예매자 이름
 * @param bookerPhoneNumber 가린 휴대폰 번호
 * @param consents          받아야 하는 확인
 */
@Schema(description = "결제 화면")
public record BookingFormResponse(
        @Schema(description = "선점 id", example = "900", requiredMode = REQUIRED)
        long holdId,

        @Schema(description = "서버 기준 남은 시간(초)", example = "412", requiredMode = REQUIRED)
        long secondsLeft,

        @ArraySchema(arraySchema = @Schema(description = "고른 티켓 — 담은 차례", requiredMode = REQUIRED))
        List<PricedTicketResponse> tickets,

        @Schema(description = "한 장이라도 쿠폰을 썼는지. 코드를 넣었는데 false면 조기예매가 더 싸다", requiredMode = REQUIRED)
        boolean couponApplied,

        @Schema(description = "쿠폰으로 깎인 금액 합계(원)", example = "0", requiredMode = REQUIRED)
        long couponDiscount,

        @Schema(description = "결제할 금액(원)", example = "80000", requiredMode = REQUIRED)
        long totalPrice,

        @Schema(description = "예매자 이름", example = "김서연", requiredMode = REQUIRED)
        String bookerName,

        @Schema(description = "가운데를 가린 휴대폰 번호", example = "010-****-5678", requiredMode = REQUIRED)
        String bookerPhoneNumber,

        @ArraySchema(arraySchema = @Schema(description = "받아야 하는 확인 — 보일 차례. 하나씩 따로 체크받는다", requiredMode = REQUIRED))
        List<ConsentResponse> consents) {

    static BookingFormResponse from(BookingFormResult result) {
        return new BookingFormResponse(result.holdId(), result.secondsLeft(), result.tickets().stream().map(PricedTicketResponse::from).toList(),
                result.couponApplied(), result.couponDiscount(), result.totalPrice(), result.bookerName(), result.bookerPhoneNumber(),
                result.consents().stream().map(ConsentResponse::from).toList());
    }

    /**
     * 티켓 한 장.
     *
     * @param zoneName     구역 이름
     * @param place        자리 표기
     * @param regularPrice 정가(원)
     * @param discountKind 적용된 할인
     * @param price        낼 가격(원)
     */
    @Schema(description = "결제할 티켓 한 장")
    public record PricedTicketResponse(
            @Schema(description = "구역 이름", example = "R석", requiredMode = REQUIRED)
            String zoneName,

            @Schema(description = "자리 — 수량형은 구역 이름", example = "R석 4열 5번", requiredMode = REQUIRED)
            String place,

            @Schema(description = "정가(원)", example = "50000", requiredMode = REQUIRED)
            long regularPrice,

            @Schema(description = "적용된 할인 — 조기예매와 쿠폰은 겹치지 않고 유리한 하나만", requiredMode = REQUIRED)
            DiscountKindCode discountKind,

            @Schema(description = "낼 가격(원)", example = "40000", requiredMode = REQUIRED)
            long price) {

        static PricedTicketResponse from(PricedTicketResult result) {
            return new PricedTicketResponse(result.zoneName(), result.place(), result.regularPrice(), DiscountKindCode.from(result.discountKind()),
                    result.price());
        }
    }

    /**
     * 받아야 하는 확인 하나.
     *
     * @param item 항목
     * @param text 문구
     */
    @Schema(description = "받아야 하는 확인 하나")
    public record ConsentResponse(
            @Schema(description = "결제를 요청할 때 되돌려 줄 항목", requiredMode = REQUIRED)
            BookingConsentItemCode item,

            @Schema(description = "체크박스 옆 문구", example = "이 좌석은 무대 일부가 보이지 않을 수 있음을 확인했습니다", requiredMode = REQUIRED)
            String text) {

        static ConsentResponse from(ConsentResult result) {
            return new ConsentResponse(BookingConsentItemCode.from(result.item()), result.text());
        }
    }
}
