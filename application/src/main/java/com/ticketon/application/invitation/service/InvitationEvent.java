package com.ticketon.application.invitation.service;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.invitation.InvitationErrorCode;
import com.ticketon.domain.invitation.InvitedPlace;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 초대권이 가리키는 행사 — 행사 · 일정 · 도면. 어느 좌석 · 구역에 초대할 수 있는지를 도면으로 본다. 자리가 비었는지는 재고가 본다({@link InvitationStock}).
 */
record InvitationEvent(Event event, EventSchedule schedule, FloorPlan floorPlan) {

    long eventId() {
        return schedule.eventId();
    }

    /** 그 회차들의 상태 — 예매가 마감됐으면 안 팔린 일반 자리에도 초대한다. */
    Map<Long, SessionStatus> statusesOf(List<Long> sessionIds, Instant now) {
        return sessionIds.stream().collect(Collectors.toMap(Function.identity(), sessionId -> statusOf(sessionId, now)));
    }

    SessionStatus statusOf(long sessionId, Instant now) {
        return schedule.timesOf(schedule.session(sessionId)).status(event.bookingSettings(), now);
    }

    /**
     * 좌석의 자리.
     *
     * @throws RuleViolationException 꺼졌거나 구역을 정하지 않은 좌석이면({@link InvitationErrorCode#SEAT_NOT_INVITABLE})
     * @throws com.ticketon.domain.error.NotFoundException 도면에 없는 좌석이면
     */
    InvitedPlace seat(long seatId) {
        Seat seat = floorPlan.seat(seatId);
        if (!isInvitable(seat)) {
            throw new RuleViolationException(InvitationErrorCode.SEAT_NOT_INVITABLE, "행사 " + eventId() + ", 좌석 " + seatId);
        }
        return InvitedPlace.seat(seat.zoneId().orElseThrow(), seatId);
    }

    static boolean isInvitable(Seat seat) {
        return seat.isActive() && seat.zoneId().isPresent();
    }

    /**
     * 수량형 구역의 자리.
     *
     * @throws RuleViolationException 지정형 구역이면({@link InvitationErrorCode#ZONE_NOT_INVITABLE_BY_COUNT})
     * @throws com.ticketon.domain.error.NotFoundException 도면에 없는 구역이면
     */
    InvitedPlace unseated(long zoneId) {
        Zone zone = floorPlan.zone(zoneId);
        if (zone.takesSeats()) {
            throw new RuleViolationException(InvitationErrorCode.ZONE_NOT_INVITABLE_BY_COUNT, "행사 " + eventId() + ", 구역 " + zoneId);
        }
        return InvitedPlace.unseated(zoneId);
    }
}
