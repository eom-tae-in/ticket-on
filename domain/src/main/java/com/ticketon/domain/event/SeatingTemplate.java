package com.ticketon.domain.event;

import java.util.List;
import java.util.Objects;

/**
 * 좌석 템플릿 — 규모에 맞춰 고르는 시작 배치(docs/02 "템플릿 우선"). 고르면 블록만 얹고, 구역(가격)은 주최자가 칠한다. 얹은 뒤에는 직접 만든 블록과
 * 똑같이 고치므로 정확히 맞출 필요가 없다. 많으면 고르는 것 자체가 일이라 네 규모와 빈 캔버스만 둔다.
 *
 * <h2>좌표</h2>
 * 좌석 한 칸을 {@value #SEAT_PITCH} × {@value #SEAT_PITCH}으로 보고 놓았다. 블록의 위치는 돌리기 전의 왼쪽 위 모서리이고, 각도는 블록 한가운데를 축으로
 * 시계 방향이다. 1열이 위쪽(무대 쪽)이고, 무대는 가운데 위에 있다고 보아 그만큼 비워 두었다. 배치도 화면이 같은 기준으로 그린다.
 */
public enum SeatingTemplate {

    /** 소극장형 100석 — 가운데 블록 하나. */
    SMALL_THEATER("소극장형", List.of(
            new TemplateBlock("가운데", 10, 10, 0, 120, 0))),

    /** 블랙박스형 150석 — 정면과, 무대 양옆에서 무대를 보게 돌려 놓은 두 블록. */
    BLACK_BOX("블랙박스형", List.of(
            new TemplateBlock("정면", 10, 9, 240, 200, 0),
            new TemplateBlock("왼쪽", 10, 3, 70, 0, 90),
            new TemplateBlock("오른쪽", 10, 3, 530, 0, 270))),

    /** 강당형 300석 — 통로 둘로 나뉜 세 블록. */
    AUDITORIUM("강당형", List.of(
            new TemplateBlock("왼쪽", 15, 6, 0, 120, 0),
            new TemplateBlock("가운데", 15, 8, 160, 120, 0),
            new TemplateBlock("오른쪽", 15, 6, 360, 120, 0))),

    /** 대학 소공연장 500석 — 통로 둘로 나뉜 세 블록. */
    CAMPUS_THEATER("대학 소공연장", List.of(
            new TemplateBlock("왼쪽", 20, 7, 0, 120, 0),
            new TemplateBlock("가운데", 20, 11, 180, 120, 0),
            new TemplateBlock("오른쪽", 20, 7, 440, 120, 0))),

    /** 빈 캔버스 — 아무것도 얹지 않는다. */
    BLANK("빈 캔버스", List.of());

    /** 좌석 한 칸의 가로 · 세로. */
    public static final int SEAT_PITCH = 20;

    private final String displayName;
    private final List<TemplateBlock> blocks;

    SeatingTemplate(String displayName, List<TemplateBlock> blocks) {
        this.displayName = displayName;
        this.blocks = blocks;
    }

    /** 화면에 보이는 이름 — "소극장형". */
    public String displayName() {
        return displayName;
    }

    /** 얹는 블록 — 얹는 차례대로. 빈 캔버스면 비어 있다. */
    public List<TemplateBlock> blocks() {
        return blocks;
    }

    /** 얹으면 생기는 좌석 수. */
    public int seatCount() {
        return blocks.stream().mapToInt(block -> block.size().seatCount()).sum();
    }

    /**
     * 템플릿의 블록 하나.
     *
     * @param name     블록 이름
     * @param size     행 × 열
     * @param position 배치도 위의 위치
     * @param angle    돌린 각도
     */
    public record TemplateBlock(BlockName name, BlockSize size, CanvasPoint position, BlockAngle angle) {

        public TemplateBlock {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(size, "size");
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(angle, "angle");
        }

        private TemplateBlock(String name, int rows, int columns, int x, int y, int angleDegrees) {
            this(BlockName.of(name), BlockSize.of(rows, columns), CanvasPoint.of(x, y), BlockAngle.ofDegrees(angleDegrees));
        }
    }
}
