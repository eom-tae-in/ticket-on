package com.ticketon.application.event.service;

import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatAttribute;
import com.ticketon.domain.event.SeatsChanged;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 고치기 전 좌석들의 구역 · 속성 · 활성 여부 — 고친 뒤와 견줘 실제로 바뀐 좌석만 알린다. 넓게 칠한 좌석 가운데 티켓이 걸린 좌석이 있어도, 그 좌석이
 * 이미 같은 값이면 막지 않게 한다.
 */
record SeatSnapshot(long eventId, Map<Long, SeatState> states) {

    /** 도면에 없는 좌석은 담지 않는다 — 고치는 메서드가 막는다. */
    static SeatSnapshot of(FloorPlan floorPlan, Set<Long> seatIds) {
        return new SeatSnapshot(floorPlan.eventId(), statesOf(floorPlan, seatIds));
    }

    Optional<SeatsChanged> changedIn(FloorPlan edited) {
        Map<Long, SeatState> now = statesOf(edited, states.keySet());
        List<Long> changed = states.keySet().stream().filter(seatId -> !states.get(seatId).equals(now.get(seatId))).sorted().toList();
        return changed.isEmpty() ? Optional.empty() : Optional.of(new SeatsChanged(eventId, changed));
    }

    private static Map<Long, SeatState> statesOf(FloorPlan floorPlan, Set<Long> seatIds) {
        return floorPlan.blocks().stream()
                .flatMap(block -> block.seats().stream())
                .filter(seat -> seatIds.contains(seat.id().orElseThrow()))
                .collect(Collectors.toUnmodifiableMap(seat -> seat.id().orElseThrow(), SeatState::of));
    }

    record SeatState(OptionalLong zoneId, SeatAttribute attribute, boolean active) {

        static SeatState of(Seat seat) {
            return new SeatState(seat.zoneId(), seat.attribute(), seat.isActive());
        }
    }
}
