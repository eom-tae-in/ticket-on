package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.SeatAttributeCode;
import com.ticketon.api.event.ZoneKindCode;
import com.ticketon.application.booking.port.in.SeatSelectionResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 좌석(매수) 선택 화면. 좌석 번호 표기와 블록 이름은 싣지 않는다(docs/02 "관객에게는 번호를 보여주지 않습니다").
 *
 * @param stage       무대 위치
 * @param zones       구역 — 범례
 * @param blocks      블록과 좌석
 * @param secondsLeft 남은 시간(초)
 */
@Schema(description = "좌석(매수) 선택 화면 — 구역 색 · 가격과 좌석 자리")
public record SeatSelectionResponse(
        @Schema(description = "무대 위치. 정하지 않았으면 null", requiredMode = NOT_REQUIRED, nullable = true)
        SeatMapPoint stage,

        @ArraySchema(arraySchema = @Schema(description = "구역 — 색 범례와 가격. 묶음권이면 그 묶음권을 파는 구역만", requiredMode = REQUIRED))
        List<ZoneChoiceResponse> zones,

        @ArraySchema(arraySchema = @Schema(description = "블록과 좌석. 묶음권이면 빈 배열", requiredMode = REQUIRED))
        List<SeatMapBlock> blocks,

        @Schema(description = "서버 기준 남은 시간(초)", example = "598", requiredMode = REQUIRED)
        long secondsLeft) {

    static SeatSelectionResponse from(SeatSelectionResult result) {
        return new SeatSelectionResponse(result.stage() == null ? null : SeatMapPoint.from(result.stage()),
                result.zones().stream().map(ZoneChoiceResponse::from).toList(), result.blocks().stream().map(SeatMapBlock::from).toList(),
                result.secondsLeft());
    }

    /** 도면 위의 한 점. */
    @Schema(description = "도면 위의 위치")
    public record SeatMapPoint(
            @Schema(description = "가로 좌표", example = "120", requiredMode = REQUIRED) int x,
            @Schema(description = "세로 좌표", example = "80", requiredMode = REQUIRED) int y) {

        static SeatMapPoint from(SeatSelectionResult.Point point) {
            return new SeatMapPoint(point.x(), point.y());
        }
    }

    /** 구역 한 줄. */
    @Schema(description = "구역 — 색과 가격")
    public record ZoneChoiceResponse(
            @Schema(description = "구역 id", example = "31", requiredMode = REQUIRED) long zoneId,
            @Schema(description = "종류 — 지정형 / 수량형", requiredMode = REQUIRED) ZoneKindCode kind,
            @Schema(description = "이름", example = "R석", requiredMode = REQUIRED) String name,
            @Schema(description = "색 — #RRGGBB", example = "#30A46C", requiredMode = REQUIRED) String color,
            @Schema(description = "정가(원)", example = "50000", requiredMode = REQUIRED) long regularPrice,
            @Schema(description = "지금 담으면 낼 가격(원) — 조기예매가 열려 있으면 그 가격", example = "35000", requiredMode = REQUIRED) long currentPrice,
            @Schema(description = "남은 자리 — 수량형만. 묶음권이면 고른 회차 가운데 가장 적은 것. 지정형이면 null", example = "120",
                    requiredMode = NOT_REQUIRED, nullable = true) Integer remaining) {

        static ZoneChoiceResponse from(SeatSelectionResult.ZoneChoice zone) {
            return new ZoneChoiceResponse(zone.zoneId(), ZoneKindCode.from(zone.kind()), zone.name(), zone.color(), zone.regularPrice(),
                    zone.currentPrice(), zone.remaining());
        }
    }

    /** 블록 — 위치 · 각도와 좌석의 격자 자리로 그린다. */
    @Schema(description = "블록 — 팔지 않는 칸은 빠져 격자가 비어 보인다")
    public record SeatMapBlock(
            @Schema(description = "위치", requiredMode = REQUIRED) SeatMapPoint position,
            @Schema(description = "돌린 각도(도)", example = "0", requiredMode = REQUIRED) int angleDegrees,
            @Schema(description = "격자의 가로줄 수", example = "10", requiredMode = REQUIRED) int rows,
            @Schema(description = "격자의 세로줄 수", example = "20", requiredMode = REQUIRED) int columns,
            @ArraySchema(arraySchema = @Schema(description = "좌석", requiredMode = REQUIRED)) List<SeatChoiceResponse> seats) {

        static SeatMapBlock from(SeatSelectionResult.Block block) {
            return new SeatMapBlock(SeatMapPoint.from(block.position()), block.angleDegrees(), block.rows(), block.columns(),
                    block.seats().stream().map(SeatChoiceResponse::from).toList());
        }
    }

    /** 좌석 하나. */
    @Schema(description = "좌석")
    public record SeatChoiceResponse(
            @Schema(description = "좌석 id", example = "10001", requiredMode = REQUIRED) long seatId,
            @Schema(description = "격자의 몇째 가로줄(1부터) — 그리는 자리일 뿐 관객에게 번호로 보이지 않는다", example = "3", requiredMode = REQUIRED) int gridRow,
            @Schema(description = "그 줄의 몇째 칸(1부터)", example = "7", requiredMode = REQUIRED) int gridColumn,
            @Schema(description = "구역 id — 색과 가격", example = "31", requiredMode = REQUIRED) long zoneId,
            @Schema(description = "속성 — 일반 · 휠체어 · 시야제한", requiredMode = REQUIRED) SeatAttributeCode attribute,
            @Schema(description = "빈자리 · 내가 고름 · 고를 수 없음", requiredMode = REQUIRED) SeatChoiceStateCode state) {

        static SeatChoiceResponse from(SeatSelectionResult.SeatChoice seat) {
            return new SeatChoiceResponse(seat.seatId(), seat.gridRow(), seat.gridColumn(), seat.zoneId(),
                    SeatAttributeCode.from(seat.attribute()), SeatChoiceStateCode.from(seat.state()));
        }
    }
}
