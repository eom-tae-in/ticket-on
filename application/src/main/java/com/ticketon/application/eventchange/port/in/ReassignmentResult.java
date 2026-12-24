package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import java.util.List;

/**
 * 재배정 안.
 *
 * @param groups    예매 건 · 초대권마다 옮겨 갈 자리 — 회차, 원래 앞자리 순
 * @param shortages 자리가 모자란 곳 — 있으면 신청할 수 없다
 */
public record ReassignmentResult(List<ReassignedGroup> groups, List<SeatShortage> shortages) {

    public static ReassignmentResult none() {
        return new ReassignmentResult(List.of(), List.of());
    }

    /**
     * 한 예매 건이나 초대권의 한 회차 자리.
     *
     * @param invitation 초대권인지. 아니면 예매다
     * @param number     화면에 보이는 뒷자리 — "...0091"
     */
    public record ReassignedGroup(boolean invitation, String number, long sessionId, DateAndTime session, String zoneName,
            List<ReassignedSeat> seats) {
    }

    /** @param newSeatId 승인 전이면 초안 도면의 좌석, 승인한 뒤면 행사의 좌석 */
    public record ReassignedSeat(long ticketId, String oldSeat, long newSeatId, String newSeat) {
    }

    /** 자리가 모자란 회차와 구역. */
    public record SeatShortage(long sessionId, DateAndTime session, String zoneName, int tickets, int seats) {
    }
}
