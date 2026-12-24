package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.BundleDayForfeitFormResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 묶음권 하루 포기 화면.
 *
 * @param ticketId       티켓 id
 * @param eventTitle     행사 이름
 * @param bundleName     묶음권 이름. 묶음권이 아니면 없다
 * @param label          티켓 표기
 * @param sessions       가리키는 회차 — 날짜 순
 * @param paidAmount     실제로 낸 돈(원)
 * @param discountKind   받은 할인
 * @param discountAmount 받은 할인 금액(원)
 * @param days           지금 포기할 수 있는 날 — 날짜 순
 */
@Schema(description = "묶음권 하루 포기 화면")
public record BundleDayForfeitFormResponse(
        @Schema(description = "티켓 id", example = "77", requiredMode = REQUIRED)
        long ticketId,

        @Schema(description = "행사 이름", example = "늦여름 페스티벌 2026", requiredMode = REQUIRED)
        String eventTitle,

        @Schema(description = "묶음권 이름. 묶음권이 아니면 없다", example = "3일권", nullable = true)
        String bundleName,

        @Schema(description = "티켓 표기", example = "스탠딩 · 2207-1", requiredMode = REQUIRED)
        String label,

        @ArraySchema(arraySchema = @Schema(description = "가리키는 회차 — 날짜 순", requiredMode = REQUIRED))
        List<TicketSessionResponse> sessions,

        @Schema(description = "실제로 낸 돈(원)", example = "89500", requiredMode = REQUIRED)
        long paidAmount,

        @Schema(description = "받은 할인", requiredMode = REQUIRED)
        DiscountKindCode discountKind,

        @Schema(description = "받은 할인 금액(원)", example = "5000", requiredMode = REQUIRED)
        long discountAmount,

        @ArraySchema(arraySchema = @Schema(description = "지금 포기할 수 있는 날 — 날짜 순. 없으면 비어 있다", requiredMode = REQUIRED))
        List<ForfeitableDayResponse> days) {

    static BundleDayForfeitFormResponse from(BundleDayForfeitFormResult result) {
        return new BundleDayForfeitFormResponse(result.ticketId(), result.eventTitle(), result.bundleName(), result.label(),
                result.sessions().stream().map(TicketSessionResponse::from).toList(), result.paidAmount(),
                DiscountKindCode.from(result.discountKind()), result.discountAmount(),
                result.days().stream()
                        .map(day -> new ForfeitableDayResponse(day.sessionId(), TicketSessionResponse.from(day.session()), day.changes(),
                                day.dayPrice(), day.dayPriceTotal(), day.refundAmount(), day.compensation()))
                        .toList());
    }

    /**
     * 포기할 수 있는 날 하나.
     *
     * @param sessionId     그날의 회차 id
     * @param session       그날의 회차
     * @param changes       바뀐 내용 — 알린 순서대로
     * @param dayPrice      산 때의 그날 가격(원)
     * @param dayPriceTotal 산 때의 날짜별 가격 합계(원)
     * @param refundAmount  돌려받을 그날 몫(원)
     * @param compensation  배상액(원)
     */
    @Schema(description = "포기할 수 있는 날 하나")
    public record ForfeitableDayResponse(
            @Schema(description = "그날의 회차 id", example = "12", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "그날의 회차", requiredMode = REQUIRED)
            TicketSessionResponse session,

            @ArraySchema(arraySchema = @Schema(description = "바뀐 내용 — 알린 순서대로", requiredMode = REQUIRED))
            List<String> changes,

            @Schema(description = "산 때의 그날 가격(원)", example = "35000", requiredMode = REQUIRED)
            long dayPrice,

            @Schema(description = "산 때의 날짜별 가격 합계(원)", example = "105000", requiredMode = REQUIRED)
            long dayPriceTotal,

            @Schema(description = "돌려받을 그날 몫(원)", example = "29833", requiredMode = REQUIRED)
            long refundAmount,

            @Schema(description = "배상액(원)", example = "2983", requiredMode = REQUIRED)
            long compensation) {
    }
}
