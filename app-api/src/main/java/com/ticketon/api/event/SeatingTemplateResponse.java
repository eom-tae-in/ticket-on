package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.event.port.in.SeatingTemplateResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 좌석 템플릿 하나 — 고르기 전에 이름 · 좌석 수 · 모양을 보인다.
 *
 * @param template  템플릿
 * @param name      이름
 * @param seatCount 좌석 수
 * @param blocks    얹는 블록
 */
@Schema(description = "좌석 템플릿")
public record SeatingTemplateResponse(
        @Schema(description = "템플릿", example = "SMALL_THEATER", requiredMode = REQUIRED)
        SeatingTemplateCode template,

        @Schema(description = "이름", example = "소극장형", requiredMode = REQUIRED)
        String name,

        @Schema(description = "얹으면 생기는 좌석 수", example = "100", requiredMode = REQUIRED)
        int seatCount,

        @ArraySchema(arraySchema = @Schema(description = "얹는 블록 — 빈 캔버스면 비어 있다", requiredMode = REQUIRED))
        List<SeatingTemplateBlockResponse> blocks) {

    static SeatingTemplateResponse from(SeatingTemplateResult result) {
        return new SeatingTemplateResponse(SeatingTemplateCode.from(result.template()), result.name(), result.seatCount(),
                result.blocks().stream()
                        .map(block -> new SeatingTemplateBlockResponse(block.name(), block.rows(), block.columns(),
                                CanvasPointResponse.from(block.position()), block.angleDegrees()))
                        .toList());
    }

    /**
     * 템플릿의 블록 하나.
     *
     * @param name         이름
     * @param rows         행 수
     * @param columns      열 수
     * @param position     위치
     * @param angleDegrees 돌린 각도(°)
     */
    @Schema(description = "템플릿의 블록 — 좌석 한 칸을 20 × 20으로 보고 놓았다. 위치는 돌리기 전의 왼쪽 위 모서리, 각도는 블록 한가운데를 축으로 시계 방향")
    public record SeatingTemplateBlockResponse(
            @Schema(description = "이름", example = "가운데", requiredMode = REQUIRED)
            String name,

            @Schema(description = "행(가로줄) 수", example = "10", requiredMode = REQUIRED)
            int rows,

            @Schema(description = "열(한 줄의 자리) 수", example = "10", requiredMode = REQUIRED)
            int columns,

            @Schema(description = "위치", requiredMode = REQUIRED)
            CanvasPointResponse position,

            @Schema(description = "돌린 각도(°) — 0 이상 360 미만", example = "0", requiredMode = REQUIRED)
            int angleDegrees) {
    }
}
