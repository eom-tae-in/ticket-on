package com.ticketon.api.pricing;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.pricing.port.in.BundleProductResult;
import com.ticketon.domain.pricing.BundleSalesHalt;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 묶음권 상품 한 줄 — 위저드 4단계의 묶음권 목록. 수정 요청의 칸 이름과 같다(이름 · 포함 날짜 · 파는 구역 · 할인율).
 *
 * @param bundleProductId 묶음권 상품 id
 * @param name            이름
 * @param dateIds         포함 날짜
 * @param zoneIds         파는 구역
 * @param discountRate    할인율(%)
 * @param startingPrice   시작 가격(원)
 * @param salesHalt       판매가 멈춘 까닭
 */
@Schema(description = "묶음권 상품")
public record BundleProductResponse(
        @Schema(description = "묶음권 상품 id", example = "71", requiredMode = REQUIRED)
        long bundleProductId,

        @Schema(description = "이름", example = "3일 통권", requiredMode = REQUIRED)
        String name,

        @ArraySchema(arraySchema = @Schema(description = "포함 날짜 id — id 순. 회차 가격 미리보기에 없는 id는 일정에서 지워진 날짜다(그 묶음권은 "
                + "고를 회차가 없어 팔리지 않는다)", requiredMode = REQUIRED))
        List<Long> dateIds,

        @ArraySchema(arraySchema = @Schema(description = "파는 구역 id — id 순", requiredMode = REQUIRED))
        List<Long> zoneIds,

        @Schema(description = "할인율(%)", example = "7", requiredMode = REQUIRED)
        int discountRate,

        @Schema(description = "시작 가격(원) — 날짜마다 가장 싼 회차를 고른 조합의 묶음권 가격(\"3일권 130,200원~\"). 한 날짜라도 고를 회차가 "
                + "없으면 null", example = "130200", requiredMode = NOT_REQUIRED, nullable = true)
        Long startingPrice,

        @Schema(description = "판매가 멈춘 까닭 — 묶은 날짜나 파는 구역이 지워져 팔 수 없을 때. 팔 수 있으면 null", requiredMode = NOT_REQUIRED,
                nullable = true)
        BundleSalesHaltResponse salesHalt) {

    static BundleProductResponse from(BundleProductResult result) {
        return new BundleProductResponse(result.bundleProductId(), result.name(), result.dateIds(), result.zoneIds(), result.discountRate(),
                result.startingPrice(), result.salesHalt() == null ? null : BundleSalesHaltResponse.from(result.salesHalt()));
    }

    /**
     * 판매가 멈춘 까닭.
     *
     * @param reason  까닭
     * @param message 화면에 보일 문구
     */
    @Schema(description = "묶음권의 판매가 멈춘 까닭 — 화면은 \"판매 멈춤 · 포함 날짜가 지워졌습니다\"처럼 보인다")
    public record BundleSalesHaltResponse(
            @Schema(description = "까닭 — INCLUDED_DATE_REMOVED(포함 날짜가 지워짐), ZONE_REMOVED(파는 구역이 지워짐), INCLUDED_DATE_CANCELLED(포함 "
                    + "날짜의 회차가 모두 취소됨)", requiredMode = REQUIRED)
            Reason reason,

            @Schema(description = "화면에 보일 문구", example = "포함 날짜가 지워졌습니다", requiredMode = REQUIRED)
            String message) {

        static BundleSalesHaltResponse from(BundleSalesHalt halt) {
            return new BundleSalesHaltResponse(Reason.from(halt), halt.description());
        }

        /** 까닭의 코드. */
        public enum Reason {
            INCLUDED_DATE_REMOVED,
            ZONE_REMOVED,
            INCLUDED_DATE_CANCELLED;

            static Reason from(BundleSalesHalt halt) {
                return switch (halt) {
                    case INCLUDED_DATE_REMOVED -> INCLUDED_DATE_REMOVED;
                    case ZONE_REMOVED -> ZONE_REMOVED;
                    case INCLUDED_DATE_CANCELLED -> INCLUDED_DATE_CANCELLED;
                };
            }
        }
    }
}
