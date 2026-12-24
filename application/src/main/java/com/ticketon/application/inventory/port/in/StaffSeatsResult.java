package com.ticketon.application.inventory.port.in;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/**
 * 회차별 관계자석 — 지정형의 판매 제외 좌석과 수량형의 관계자 확보 수.
 *
 * @param eventId  행사 id
 * @param sessions 끝나지 않았고 취소되지 않은 회차, 일정 순서. 관계자석을 바꿀 수 있는 회차들이다
 */
public record StaffSeatsResult(long eventId, List<SessionStaffSeats> sessions) {

    public StaffSeatsResult {
        sessions = List.copyOf(sessions);
    }

    /**
     * 한 회차의 관계자석. 꺼진(비활성) 좌석은 어디에도 넣지 않는다.
     *
     * @param sessionId           회차 id
     * @param date                날짜
     * @param startTime           회차형의 시작 시각. 종일형이면 null
     * @param excludedSeatIds     판매 제외한 좌석 — 초대권이 걸린 것도 든다
     * @param invitedSeatIds      초대권이 걸린 좌석
     * @param notExcludableSeatIds 팔렸거나 예매 중이거나 일반 좌석에 초대권이 걸려 지금 판매 제외할 수 없는 좌석
     * @param quantityZones       수량형 구역마다의 관계자 확보
     */
    public record SessionStaffSeats(long sessionId, LocalDate date, LocalTime startTime, List<Long> excludedSeatIds,
            List<Long> invitedSeatIds, List<Long> notExcludableSeatIds, List<ZoneStaffReservation> quantityZones) {

        public SessionStaffSeats {
            Objects.requireNonNull(date, "date");
            excludedSeatIds = List.copyOf(excludedSeatIds);
            invitedSeatIds = List.copyOf(invitedSeatIds);
            notExcludableSeatIds = List.copyOf(notExcludableSeatIds);
            quantityZones = List.copyOf(quantityZones);
        }
    }

    /**
     * 한 회차에서 수량형 구역 하나의 관계자 확보.
     *
     * @param zoneId             구역 id
     * @param staffReservedCount 관계자 확보 수
     * @param invitedCount       발권한 초대권 수
     * @param remaining          관객에게 팔 수 있는 남은 자리
     */
    public record ZoneStaffReservation(long zoneId, int staffReservedCount, int invitedCount, int remaining) {
    }
}
