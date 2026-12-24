package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import java.time.Instant;
import java.util.Map;

/**
 * 배치가 다른 장소로 옮길 때 함께 신청하는 새 도면과 재배정 안(docs/04 "배치가 다르면 — 첫 회차 전에만 도면을 바꿉니다").
 *
 * @param draftEventId 새 도면을 그린 초안 행사 — 이 행사에서 복사해 고친 것이고 목록에는 보이지 않는다
 * @param seatOfTicket 티켓마다 옮겨 갈 초안의 좌석. 신청한 뒤에 팔린 표는 들어 있지 않다
 */
public record NewFloorPlan(long draftEventId, Map<Long, Long> seatOfTicket) {

    public NewFloorPlan {
        seatOfTicket = Map.copyOf(seatOfTicket);
    }

    /**
     * 이미 공연한 회차 표의 좌석 번호가 바뀌면 안 된다.
     *
     * @throws RuleViolationException 취소하지 않은 회차가 하나라도 시작했으면({@link EventChangeErrorCode#FLOOR_PLAN_CHANGE_CLOSED})
     */
    public static void requireBeforeFirstSession(EventSchedule schedule, Instant now) {
        if (schedule.sessions().stream().anyMatch(session -> !session.isCancelled() && !now.isBefore(schedule.timesOf(session).startsAt()))) {
            throw new RuleViolationException(EventChangeErrorCode.FLOOR_PLAN_CHANGE_CLOSED, "행사 " + schedule.eventId());
        }
    }
}
