package com.ticketon.application.eventchange.port.in;

import java.util.List;

/**
 * 새로 그리는 배치도와 재배정 안.
 *
 * @param draftEventId 배치도를 고치는 초안 행사. 아직 시작하지 않았으면 null
 * @param zonesMatch   구역의 이름 · 가격 · 정원이 지금과 같은지. 다르면 재배정 안을 만들지 못한다
 * @param reassignment 재배정 안
 * @param zones        구역마다 고를 수 있는 새 좌석
 */
public record NewFloorPlanResult(Long draftEventId, boolean zonesMatch, ReassignmentResult reassignment, List<ZoneSeats> zones) {

    public static NewFloorPlanResult notStarted() {
        return new NewFloorPlanResult(null, true, ReassignmentResult.none(), List.of());
    }

    /** 구역과 그 구역의 새 좌석 — 앞자리 순. */
    public record ZoneSeats(String zoneName, List<SeatChoice> seats) {
    }

    /** 고를 수 있는 새 좌석. */
    public record SeatChoice(long seatId, String label) {
    }
}
