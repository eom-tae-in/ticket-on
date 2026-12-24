package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.PaymentHistoryResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 결제 · 환불 내역.
 *
 * @param bookingNumber   보이는 예매번호
 * @param eventTitle      행사 이름
 * @param entries         내역 줄 — 오래된 것부터
 * @param heldCompensation 관리자가 확인하고 있는 배상 합계(원)
 * @param discountSummary 적용된 할인
 * @param netPaidAmount   실 결제액(원)
 */
@Schema(description = "결제 · 환불 내역")
public record PaymentHistoryResponse(
        @Schema(description = "보이는 예매번호", example = "...0091", requiredMode = REQUIRED)
        String bookingNumber,

        @Schema(description = "행사 이름", example = "봄밤의 낭독극", requiredMode = REQUIRED)
        String eventTitle,

        @ArraySchema(arraySchema = @Schema(description = "내역 줄 — 오래된 것부터", requiredMode = REQUIRED))
        List<EntryResponse> entries,

        @Schema(description = "불가항력인지 관리자가 확인하고 있는 배상 합계(원). 없으면 0 — 내역의 줄은 배상하기로 정한 뒤에 생긴다", example = "0", requiredMode = REQUIRED)
        long heldCompensation,

        @Schema(description = "적용된 할인", example = "조기예매 2매", requiredMode = REQUIRED)
        String discountSummary,

        @Schema(description = "실 결제액(원)", example = "80000", requiredMode = REQUIRED)
        long netPaidAmount) {

    static PaymentHistoryResponse from(PaymentHistoryResult result) {
        return new PaymentHistoryResponse(result.bookingNumber(), result.eventTitle(), result.entries().stream().map(EntryResponse::from).toList(),
                result.heldCompensation(), result.discountSummary(), result.netPaidAmount());
    }

    /**
     * 내역 한 줄.
     *
     * @param kind         종류
     * @param label        종류 문구
     * @param description  까닭
     * @param amount       움직인 금액(원). 부호는 없다
     * @param returned     관객에게 돌아간 돈인지
     * @param occurredAt   움직인 시각
     * @param ticketLabels 대상 티켓 표기
     */
    @Schema(description = "내역 한 줄")
    public record EntryResponse(
            @Schema(description = "종류", requiredMode = REQUIRED)
            PaymentHistoryEntryKindCode kind,

            @Schema(description = "종류 문구", example = "결제", requiredMode = REQUIRED)
            String label,

            @Schema(description = "까닭", example = "4열 5·6번 · 3/15 19:30", requiredMode = REQUIRED)
            String description,

            @Schema(description = "움직인 금액(원). 부호는 없다", example = "80000", requiredMode = REQUIRED)
            long amount,

            @Schema(description = "관객에게 돌아간 돈인지", requiredMode = REQUIRED)
            boolean returned,

            @Schema(description = "움직인 시각", requiredMode = REQUIRED)
            OffsetDateTime occurredAt,

            @ArraySchema(arraySchema = @Schema(description = "대상 티켓 표기", requiredMode = REQUIRED))
            List<String> ticketLabels) {

        static EntryResponse from(PaymentHistoryResult.Entry entry) {
            return new EntryResponse(PaymentHistoryEntryKindCode.from(entry.kind()), entry.label(), entry.description(), entry.amount(),
                    entry.returned(), entry.occurredAt().atZone(KoreanTime.ZONE).toOffsetDateTime(), entry.ticketLabels());
        }
    }
}
