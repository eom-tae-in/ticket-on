package com.ticketon.application.event.port.in;

import com.ticketon.domain.event.SeatingTemplate;
import java.util.List;
import java.util.Objects;

/**
 * 좌석 템플릿 하나.
 *
 * @param template  템플릿
 * @param name      이름 — "소극장형"
 * @param seatCount 얹으면 생기는 좌석 수
 * @param blocks    얹는 블록. 빈 캔버스면 비어 있다
 */
public record SeatingTemplateResult(SeatingTemplate template, String name, int seatCount, List<TemplateBlockResult> blocks) {

    public SeatingTemplateResult {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(name, "name");
        blocks = List.copyOf(Objects.requireNonNull(blocks, "blocks"));
    }

    /**
     * 템플릿의 블록 하나.
     *
     * @param name         이름
     * @param rows         행 수
     * @param columns      열 수
     * @param position     배치도 위의 위치
     * @param angleDegrees 돌린 각도(°)
     */
    public record TemplateBlockResult(String name, int rows, int columns, CanvasPointResult position, int angleDegrees) {

        public TemplateBlockResult {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(position, "position");
        }
    }
}
