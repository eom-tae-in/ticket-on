package com.ticketon.domain.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.domain.error.RuleViolationException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("좌석 템플릿 (docs/02 \"템플릿 우선\")")
class SeatingTemplateTest {

    private static final long EVENT_ID = 7;

    private final FloorPlan floorPlan = FloorPlan.empty(EVENT_ID);

    @ParameterizedTest(name = "{0} — {1}석, 블록 {2}개")
    @CsvSource({"SMALL_THEATER, 100, 1", "BLACK_BOX, 150, 3", "AUDITORIUM, 300, 3", "CAMPUS_THEATER, 500, 3", "BLANK, 0, 0"})
    @DisplayName("이름에 적힌 만큼 좌석이 생기고, 구역은 칠해져 있지 않다")
    void seatCounts(SeatingTemplate template, int seats, int blocks) {
        floorPlan.applyTemplate(template, false);

        assertThat(template.seatCount()).isEqualTo(seats);
        assertThat(floorPlan.blocks()).hasSize(blocks);
        assertThat(floorPlan.blocks().stream().flatMap(block -> block.seats().stream()))
                .hasSize(seats)
                .allSatisfy(seat -> assertThat(seat.zoneId()).isEmpty());
        assertThat(floorPlan.zones()).isEmpty();
        assertThat(floorPlan.stagePosition()).isEmpty();
    }

    @Test
    @DisplayName("블랙박스형은 정면 10 × 9와 양옆 10 × 3이고, 양옆은 무대를 보게 돌려 놓는다")
    void blackBoxFacesStage() {
        assertThat(SeatingTemplate.BLACK_BOX.blocks())
                .extracting(block -> block.name().value() + " " + block.size().rows() + "×" + block.size().columns() + " "
                        + block.angle().degrees() + "°")
                .containsExactly("정면 10×9 0°", "왼쪽 10×3 90°", "오른쪽 10×3 270°");
    }

    @Test
    @DisplayName("돌린 모양까지 따져도 블록끼리 겹치지 않는다")
    void blocksDoNotOverlap() {
        for (SeatingTemplate template : SeatingTemplate.values()) {
            List<double[]> boxes = template.blocks().stream().map(SeatingTemplateTest::drawnBox).toList();
            for (int first = 0; first < boxes.size(); first++) {
                for (int second = first + 1; second < boxes.size(); second++) {
                    double[] a = boxes.get(first);
                    double[] b = boxes.get(second);
                    assertThat(a[2] <= b[0] || b[2] <= a[0] || a[3] <= b[1] || b[3] <= a[1]).as("%s의 %d · %d번째 블록", template, first, second).isTrue();
                }
            }
        }
    }

    @Test
    @DisplayName("이미 블록이 있으면 확인해야 지우고 얹는다 — 확인하지 않으면 그대로다")
    void replacesOnlyWhenConfirmed() {
        SeatBlock mine = floorPlan.addBlock(BlockName.of("1층"), BlockSize.of(2, 3), CanvasPoint.ORIGIN, BlockAngle.NONE);

        assertThatExceptionOfType(RuleViolationException.class)
                .isThrownBy(() -> floorPlan.applyTemplate(SeatingTemplate.SMALL_THEATER, false))
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(EventErrorCode.SEATING_TEMPLATE_REPLACES_BLOCKS));
        assertThat(floorPlan.blocks()).containsExactly(mine);

        assertThat(floorPlan.applyTemplate(SeatingTemplate.SMALL_THEATER, true)).containsExactly(mine);
        assertThat(floorPlan.blocks()).extracting(block -> block.name().value()).containsExactly("가운데");
        assertThat(floorPlan.applyTemplate(SeatingTemplate.BLANK, true)).hasSize(1);
        assertThat(floorPlan.blocks()).isEmpty();
    }

    @Test
    @DisplayName("템플릿의 블록 이름을 구역이 쓰고 있으면 막히고, 지우려던 블록이 그대로 남는다")
    void zoneNameCollisionChangesNothing() {
        SeatBlock mine = floorPlan.addBlock(BlockName.of("1층"), BlockSize.of(2, 3), CanvasPoint.ORIGIN, BlockAngle.NONE);
        floorPlan.addDesignatedZone(ZoneName.of("오른쪽"), ZoneColor.of("#E5484D"), ZoneBasePrice.of(50_000));

        assertThatExceptionOfType(RuleViolationException.class)
                .isThrownBy(() -> floorPlan.applyTemplate(SeatingTemplate.AUDITORIUM, true))
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(EventErrorCode.BLOCK_NAME_TAKEN_BY_ZONE));
        assertThat(floorPlan.blocks()).containsExactly(mine);
    }

    /** 화면에 그려지는 네모 — 왼쪽 · 위 · 오른쪽 · 아래. 90° · 270°로 돌리면 가로와 세로가 바뀐다. */
    private static double[] drawnBox(SeatingTemplate.TemplateBlock block) {
        double width = block.size().columns() * SeatingTemplate.SEAT_PITCH;
        double height = block.size().rows() * SeatingTemplate.SEAT_PITCH;
        double centerX = block.position().x() + width / 2;
        double centerY = block.position().y() + height / 2;
        boolean turned = block.angle().degrees() % 180 != 0;
        double drawnWidth = turned ? height : width;
        double drawnHeight = turned ? width : height;
        return new double[] {centerX - drawnWidth / 2, centerY - drawnHeight / 2, centerX + drawnWidth / 2, centerY + drawnHeight / 2};
    }
}
