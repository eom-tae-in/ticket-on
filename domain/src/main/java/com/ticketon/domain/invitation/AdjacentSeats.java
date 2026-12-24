package com.ticketon.domain.invitation;

import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * 연석 추천(docs/09 "연석 자동 추천 규칙") — 쓸 수 있는 좌석 가운데 붙어 있는 자리를 찾는다.
 * <ol>
 *   <li>같은 열에 이어진 자리가 있으면 그것. 앞 열부터 보고, 같은 열이면 딱 맞는 짧은 줄부터 써서 긴 줄을 남겨 둔다.</li>
 *   <li>없으면 <b>앞뒤 두 열</b>로 나눈다. 한 열에 되도록 많이 앉히고, 나머지를 바로 앞이나 뒤 열에서 가장 많이 겹치는 자리에 둔다.</li>
 * </ol>
 * 통로는 건너지 않는다 — 블록의 경계와, 같은 열 안의 꺼진 좌석 칸이 통로다. 팔렸거나 이미 쓴 자리도 그 사이를 끊는다.
 *
 * @param seatIds 추천한 좌석 — 앞 열부터, 같은 열은 번호 순
 * @param rowCount 몇 열에 걸치는지. 1 또는 2
 */
public record AdjacentSeats(List<Long> seatIds, int rowCount) {

    public AdjacentSeats {
        seatIds = List.copyOf(seatIds);
    }

    /**
     * @param usableSeatIds 쓸 수 있는 좌석 — 그 회차의 관계자석, 예매가 마감됐으면 빈 일반 좌석도
     * @param count         붙어 앉을 사람 수 (1 이상)
     * @return 두 열로 나눠도 없으면 비어 있다
     */
    public static Optional<AdjacentSeats> recommend(FloorPlan floorPlan, Set<Long> usableSeatIds, int count) {
        Objects.requireNonNull(usableSeatIds, "usableSeatIds");
        if (count < 1) {
            throw new IllegalArgumentException("사람 수는 1 이상이어야 합니다: " + count);
        }
        List<Run> runs = floorPlan.blocks().stream().flatMap(block -> runsIn(block, usableSeatIds)).toList();
        return inOneRow(runs, count).or(() -> inTwoRows(runs, count));
    }

    private static Optional<AdjacentSeats> inOneRow(List<Run> runs, int count) {
        return runs.stream()
                .filter(run -> run.length() >= count)
                .min(Comparator.comparingInt(Run::row).thenComparingInt(Run::length))
                .map(run -> new AdjacentSeats(run.seats().subList(0, count).stream().map(AdjacentSeats::idOf).toList(), 1));
    }

    private static Optional<AdjacentSeats> inTwoRows(List<Run> runs, int count) {
        TwoRows best = null;
        for (Run front : runs) {
            for (Run back : runs) {
                if (back.block() == front.block() && back.row() == front.row() + 1 && front.length() + back.length() >= count) {
                    TwoRows candidate = TwoRows.of(front, back, count);
                    if (candidate.overlap() > 0 && (best == null || TwoRows.PREFERENCE.compare(candidate, best) < 0)) {
                        best = candidate;
                    }
                }
            }
        }
        return Optional.ofNullable(best)
                .map(rows -> new AdjacentSeats(Stream.concat(rows.front().stream(), rows.back().stream()).map(AdjacentSeats::idOf).toList(), 2));
    }

    /** 한 블록의 열마다 이어진 자리 묶음. */
    private static Stream<Run> runsIn(SeatBlock block, Set<Long> usableSeatIds) {
        TreeMap<Integer, List<Seat>> rows = new TreeMap<>();
        block.seats().stream()
                .filter(seat -> seat.isActive() && usableSeatIds.contains(idOf(seat)))
                .sorted(Comparator.comparingInt(AdjacentSeats::numberOf))
                .forEach(seat -> rows.computeIfAbsent(seat.number().row(), row -> new ArrayList<>()).add(seat));
        return rows.entrySet().stream().flatMap(entry -> split(block, entry.getKey(), entry.getValue()).stream());
    }

    private static List<Run> split(SeatBlock block, int row, List<Seat> seats) {
        List<Run> runs = new ArrayList<>();
        int start = 0;
        for (int index = 1; index <= seats.size(); index++) {
            if (index == seats.size() || numberOf(seats.get(index)) != numberOf(seats.get(index - 1)) + 1) {
                runs.add(new Run(block, row, seats.subList(start, index)));
                start = index;
            }
        }
        return runs;
    }

    private static long idOf(Seat seat) {
        return seat.id().orElseThrow();
    }

    private static int numberOf(Seat seat) {
        return seat.number().number();
    }

    /** 한 열에서 끊기지 않고 이어진 자리. */
    private record Run(SeatBlock block, int row, List<Seat> seats) {

        int length() {
            return seats.size();
        }
    }

    /** 앞뒤 두 열에 나눠 앉은 자리. */
    private record TwoRows(int row, List<Seat> front, List<Seat> back, int overlap) {

        /** 많이 겹치는 것부터, 같으면 앞 열부터. */
        static final Comparator<TwoRows> PREFERENCE = Comparator.comparingInt(TwoRows::overlap).reversed().thenComparingInt(TwoRows::row);

        /** 긴 쪽 열을 채우고 나머지를 다른 열에서 가장 많이 겹치는 자리에 둔다. */
        static TwoRows of(Run front, Run back, int count) {
            boolean frontIsMain = front.length() >= back.length();
            Run main = frontIsMain ? front : back;
            Run other = frontIsMain ? back : front;
            List<Seat> mainSeats = main.seats();
            int rest = count - mainSeats.size();
            List<Seat> restSeats = List.of();
            int overlap = -1;
            for (int start = 0; start + rest <= other.length(); start++) {
                List<Seat> window = other.seats().subList(start, start + rest);
                int windowOverlap = overlapOf(mainSeats, window);
                if (windowOverlap > overlap) {
                    restSeats = window;
                    overlap = windowOverlap;
                }
            }
            return new TwoRows(front.row(), frontIsMain ? mainSeats : restSeats, frontIsMain ? restSeats : mainSeats, overlap);
        }

        private static int overlapOf(List<Seat> seats, List<Seat> others) {
            int from = Math.max(numberOf(seats.getFirst()), numberOf(others.getFirst()));
            int to = Math.min(numberOf(seats.getLast()), numberOf(others.getLast()));
            return Math.max(0, to - from + 1);
        }
    }
}
