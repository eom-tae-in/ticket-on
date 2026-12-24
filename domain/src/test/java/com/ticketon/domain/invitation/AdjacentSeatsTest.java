package com.ticketon.domain.invitation;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.domain.event.BlockAngle;
import com.ticketon.domain.event.BlockName;
import com.ticketon.domain.event.BlockSize;
import com.ticketon.domain.event.CanvasPoint;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatAttribute;
import com.ticketon.domain.event.SeatBlock;
import com.ticketon.domain.event.SeatNumber;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.event.ZoneBasePrice;
import com.ticketon.domain.event.ZoneColor;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.event.ZoneName;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 좌석 id는 블록 · 열 · 번호를 이어 쓴다 — 1번 블록 2열 3번은 10203. */
@DisplayName("연석 추천 — 같은 열, 없으면 앞뒤 두 열. 통로는 건너지 않는다")
class AdjacentSeatsTest {

    private static final int ROWS = 3;
    private static final int COLUMNS = 12;

    private static long seat(int block, int row, int number) {
        return block * 10_000L + row * 100L + number;
    }

    private static Set<Long> seats(int block, int row, int from, int to) {
        Set<Long> ids = new HashSet<>();
        for (int number = from; number <= to; number++) {
            ids.add(seat(block, row, number));
        }
        return ids;
    }

    @SafeVarargs
    private static Set<Long> union(Set<Long>... parts) {
        Set<Long> all = new HashSet<>();
        for (Set<Long> part : parts) {
            all.addAll(part);
        }
        return all;
    }

    /** 3열 × 12번인 블록 둘. 고른 좌석은 꺼 둔다. */
    private static FloorPlan hall(Set<Long> inactive) {
        return FloorPlan.restore(7L, List.of(Zone.restore(1L, ZoneKind.DESIGNATED, ZoneName.of("R석"), ZoneColor.of("#E5484D"),
                ZoneBasePrice.of(50_000), null)), List.of(block(1, inactive), block(2, inactive)), null);
    }

    private static SeatBlock block(int id, Set<Long> inactive) {
        List<Seat> seats = new ArrayList<>();
        for (int row = 1; row <= ROWS; row++) {
            for (int number = 1; number <= COLUMNS; number++) {
                long seatId = seat(id, row, number);
                seats.add(Seat.restore(seatId, SeatNumber.of(row, number), 1L, SeatAttribute.GENERAL, !inactive.contains(seatId)));
            }
        }
        return SeatBlock.restore(id, BlockName.of("블록 " + id), BlockSize.of(ROWS, COLUMNS), CanvasPoint.of(id * 1000, 0), BlockAngle.NONE, seats);
    }

    private static List<Long> recommend(Set<Long> usable, int count) {
        return recommend(Set.of(), usable, count);
    }

    private static List<Long> recommend(Set<Long> inactive, Set<Long> usable, int count) {
        return AdjacentSeats.recommend(hall(inactive), usable, count).map(AdjacentSeats::seatIds).orElse(List.of());
    }

    @Test
    @DisplayName("한 열에 10석이 이어지면 그 열을 추천한다 — 앞 열부터")
    void oneRow() {
        assertThat(recommend(union(seats(1, 2, 1, 10), seats(1, 3, 1, 12)), 10)).containsExactlyElementsOf(seats(1, 2, 1, 10).stream().sorted().toList());
    }

    @Test
    @DisplayName("같은 열이면 딱 맞는 짧은 줄부터 써서 긴 줄을 남긴다")
    void shorterRunFirst() {
        assertThat(recommend(union(seats(1, 1, 1, 6), seats(1, 1, 9, 10)), 2)).containsExactly(seat(1, 1, 9), seat(1, 1, 10));
    }

    @Test
    @DisplayName("한 열에 6석뿐이면 앞뒤 두 열로 6 + 4로 나누고, 겹쳐 앉힌다")
    void twoRows() {
        List<Long> recommended = recommend(union(seats(1, 1, 3, 8), seats(1, 2, 1, 5)), 10);

        assertThat(recommended).hasSize(10).containsAll(seats(1, 1, 3, 8)).containsAll(seats(1, 2, 2, 5));
        assertThat(AdjacentSeats.recommend(hall(Set.of()), union(seats(1, 1, 3, 8), seats(1, 2, 1, 5)), 10).orElseThrow().rowCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("같은 열의 꺼진 좌석은 통로다 — 통로 너머와 이어 앉히지 않는다")
    void aisleInRow() {
        Set<Long> aisle = Set.of(seat(1, 1, 6), seat(1, 2, 6), seat(1, 3, 6));
        Set<Long> firstRow = union(seats(1, 1, 1, 5), seats(1, 1, 7, 11));

        assertThat(recommend(aisle, firstRow, 6)).isEmpty();
        assertThat(recommend(aisle, union(firstRow, seats(1, 2, 7, 8)), 6)).containsExactlyInAnyOrderElementsOf(
                union(seats(1, 1, 7, 11), seats(1, 2, 7, 7)));
    }

    @Test
    @DisplayName("블록 경계도 통로다 — 다른 블록의 같은 열 · 앞뒤 열을 섞지 않는다")
    void blockBoundary() {
        assertThat(recommend(union(seats(1, 1, 10, 12), seats(2, 1, 1, 3), seats(2, 2, 10, 12)), 6)).isEmpty();
    }

    @Test
    @DisplayName("앞뒤 열이라도 옆으로 비껴 있으면 붙은 자리가 아니다. 한 열 건너도 아니다")
    void notTouching() {
        assertThat(recommend(union(seats(1, 1, 1, 3), seats(1, 2, 8, 10)), 6)).isEmpty();
        assertThat(recommend(union(seats(1, 1, 1, 3), seats(1, 3, 1, 3)), 6)).isEmpty();
    }

    @Test
    @DisplayName("쓸 수 있는 자리가 모자라면 추천하지 않는다")
    void notEnough() {
        assertThat(recommend(seats(1, 1, 1, 2), 3)).isEmpty();
        assertThat(recommend(Set.of(), 1)).isEmpty();
    }
}
