package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.organizer.RejectionReason;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 연기 · 장소 변경 신청 하나 — 운영진이 내고 관리자가 승인해야 반영된다(docs/04 "회차 연기", "장소 변경"). 장소와 일시가 함께 바뀌면 신청 하나다. 통지가 두 번
 * 가면 첫 통지를 받고 환불한 사람이 두 번째 변경을 모른다.
 */
public final class EventChangeRequest {

    private final Long id;
    private final long eventId;
    private final VenueMove venueMove;
    private final SessionMoves sessionMoves;
    private final NewFloorPlan newFloorPlan;
    private final ChangeReason reason;
    private final long requesterStaffAccountId;
    private final Instant requestedAt;
    private EventChangeRequestStatus status;
    private Instant closedAt;
    private RejectionReason rejectionReason;

    private EventChangeRequest(Long id, long eventId, VenueMove venueMove, SessionMoves sessionMoves, NewFloorPlan newFloorPlan,
            ChangeReason reason, long requesterStaffAccountId, Instant requestedAt, EventChangeRequestStatus status, Instant closedAt,
            RejectionReason rejectionReason) {
        if (venueMove == null && sessionMoves.values().size() != 1) {
            throw new IllegalArgumentException("연기는 회차 하나를 옮깁니다: " + sessionMoves);
        }
        if (venueMove == null && newFloorPlan != null) {
            throw new IllegalArgumentException("도면은 장소를 바꿀 때만 바꿉니다: 행사 " + eventId);
        }
        if ((status == EventChangeRequestStatus.REQUESTED) != (closedAt == null)
                || (status == EventChangeRequestStatus.REJECTED) != (rejectionReason != null)) {
            throw new IllegalArgumentException("신청의 상태와 처리 시각 · 반려 사유가 맞지 않습니다: " + status);
        }
        this.id = id;
        this.eventId = eventId;
        this.venueMove = venueMove;
        this.sessionMoves = sessionMoves;
        this.newFloorPlan = newFloorPlan;
        this.reason = Objects.requireNonNull(reason, "reason");
        this.requesterStaffAccountId = requesterStaffAccountId;
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.status = status;
        this.closedAt = closedAt;
        this.rejectionReason = rejectionReason;
    }

    /**
     * 신청한다. 승인하면 될 일인지 지금 일정에 옮겨 보고 받는다 — 넘긴 일정은 바뀌므로 저장하지 않는다.
     *
     * @param venueMove 장소도 바꾸면 그 내용, 연기면 null
     * @param newFloorPlan 배치도 다르면 새 도면과 재배정 안, 아니면 null
     * @param pending   그 행사에서 승인을 기다리는 신청
     * @throws RuleViolationException 같은 회차의 연기나 장소 변경이 이미 기다리면, 새 장소가 지금과 같으면, 옮길 수 없는 회차가 있으면, 앞으로 열릴 회차가 없으면
     */
    public static EventChangeRequest submit(Event event, EventSchedule schedule, VenueMove venueMove, SessionMoves sessionMoves,
            NewFloorPlan newFloorPlan, ChangeReason reason, long requesterStaffAccountId, List<EventChangeRequest> pending, Instant now) {
        long eventId = schedule.eventId();
        if (pending.stream().anyMatch(other -> other.overlaps(venueMove != null, sessionMoves.sessionIds()))) {
            throw new RuleViolationException(EventChangeErrorCode.CHANGE_REQUEST_ALREADY_PENDING, "행사 " + eventId);
        }
        if (venueMove != null && venueMove.after().equals(event.basicInformation().venue())) {
            throw new RuleViolationException(EventChangeErrorCode.VENUE_SAME_AS_CURRENT, "행사 " + eventId);
        }
        EventChangeRequest request = new EventChangeRequest(null, eventId, venueMove, sessionMoves, newFloorPlan, reason, requesterStaffAccountId,
                now, EventChangeRequestStatus.REQUESTED, null, null);
        request.affectedSessionIds(schedule, now);
        request.requireFloorPlanChangeable(schedule, now);
        sessionMoves.applyTo(schedule, now);
        return request;
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static EventChangeRequest restore(long id, long eventId, VenueMove venueMove, SessionMoves sessionMoves, NewFloorPlan newFloorPlan,
            ChangeReason reason, long requesterStaffAccountId, Instant requestedAt, EventChangeRequestStatus status, Instant closedAt,
            RejectionReason rejectionReason) {
        return new EventChangeRequest(id, eventId, venueMove, sessionMoves, newFloorPlan, reason, requesterStaffAccountId, requestedAt, status,
                closedAt, rejectionReason);
    }

    private boolean overlaps(boolean changesVenue, Set<Long> sessionIds) {
        return changesVenue && venueMove != null || sessionMoves.sessionIds().stream().anyMatch(sessionIds::contains);
    }

    /**
     * 바뀌는 회차 — 연기는 그 회차, 장소 변경은 아직 끝나지 않은 회차 전부다. 이미 끝난 회차의 표는 바뀐 것이 없다.
     *
     * @throws RuleViolationException 하나도 없으면({@link EventChangeErrorCode#NO_SESSION_TO_CHANGE})
     */
    public Set<Long> affectedSessionIds(EventSchedule schedule, Instant now) {
        if (venueMove == null) {
            return sessionMoves.sessionIds();
        }
        Set<Long> remaining = remainingSessions(schedule, now).stream().map(session -> session.id().orElseThrow())
                .collect(Collectors.toUnmodifiableSet());
        if (remaining.isEmpty()) {
            throw new RuleViolationException(EventChangeErrorCode.NO_SESSION_TO_CHANGE, "행사 " + eventId);
        }
        return remaining;
    }

    /** 취소되지 않았고 아직 끝나지 않은 회차 — 장소가 바뀌면 이 회차들이 옮겨 간다. */
    public static List<EventSession> remainingSessions(EventSchedule schedule, Instant now) {
        return schedule.sessions().stream().filter(session -> !session.isCancelled() && !hasEnded(schedule, session, now)).toList();
    }

    private static boolean hasEnded(EventSchedule schedule, EventSession session, Instant now) {
        return session.stoppedAt().isPresent()
                || !now.isBefore(schedule.timesOf(session).endsAt().orElse(schedule.timesOf(session).startsAt()));
    }

    /**
     * 승인해 행사와 일정에 반영한다. 저장은 부르는 쪽이 한다.
     *
     * @throws RuleViolationException 이미 처리했으면, 그사이 옮길 수 없게 됐으면 — 관리자는 반려한다
     */
    public void approve(Event event, EventSchedule schedule, Instant now) {
        close(EventChangeRequestStatus.APPROVED, now);
        requireFloorPlanChangeable(schedule, now);
        sessionMoves.withoutCancelled(schedule).applyTo(schedule, now);
        if (venueMove != null) {
            event.applyApprovedVenue(venueMove.applyTo(event.basicInformation()), now);
        }
        event.reflectSessionMoves(schedule, now);
    }

    private void requireFloorPlanChangeable(EventSchedule schedule, Instant now) {
        if (newFloorPlan != null) {
            NewFloorPlan.requireBeforeFirstSession(schedule, now);
        }
    }

    /** @throws RuleViolationException 이미 처리했으면({@link EventChangeErrorCode#CHANGE_REQUEST_ALREADY_CLOSED}) */
    public void reject(RejectionReason reasonForOrganizer, Instant now) {
        close(EventChangeRequestStatus.REJECTED, now);
        rejectionReason = Objects.requireNonNull(reasonForOrganizer, "reasonForOrganizer");
    }

    /** @throws RuleViolationException 이미 처리했으면({@link EventChangeErrorCode#CHANGE_REQUEST_ALREADY_CLOSED}) */
    public void withdraw(Instant now) {
        close(EventChangeRequestStatus.WITHDRAWN, now);
    }

    /** 회차가 취소돼 승인할 것이 없어졌는지 — 옮기려던 회차가 취소됐거나, 장소를 바꾸려는데 남은 회차가 없다. */
    public boolean isPointlessIn(EventSchedule schedule, Instant now) {
        return venueMove == null ? sessionMoves.withoutCancelled(schedule).isEmpty()
                : remainingSessions(schedule, now).isEmpty();
    }

    private void close(EventChangeRequestStatus closed, Instant now) {
        if (status != EventChangeRequestStatus.REQUESTED) {
            throw new RuleViolationException(EventChangeErrorCode.CHANGE_REQUEST_ALREADY_CLOSED, "신청 " + id + " — " + status);
        }
        status = closed;
        closedAt = Objects.requireNonNull(now, "now");
    }

    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public EventChangeRequestKind kind() {
        return venueMove == null ? EventChangeRequestKind.POSTPONEMENT : EventChangeRequestKind.VENUE_CHANGE;
    }

    /** 연기면 비어 있다. */
    public Optional<VenueMove> venueMove() {
        return Optional.ofNullable(venueMove);
    }

    public SessionMoves sessionMoves() {
        return sessionMoves;
    }

    /** 좌석 배치가 그대로면 비어 있다. */
    public Optional<NewFloorPlan> newFloorPlan() {
        return Optional.ofNullable(newFloorPlan);
    }

    public ChangeReason reason() {
        return reason;
    }

    public long requesterStaffAccountId() {
        return requesterStaffAccountId;
    }

    public Instant requestedAt() {
        return requestedAt;
    }

    public EventChangeRequestStatus status() {
        return status;
    }

    /** 승인 · 반려 · 취소한 시각. 기다리는 중이면 비어 있다. */
    public Optional<Instant> closedAt() {
        return Optional.ofNullable(closedAt);
    }

    public Optional<RejectionReason> rejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }
}
