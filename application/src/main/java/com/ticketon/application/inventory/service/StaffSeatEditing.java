package com.ticketon.application.inventory.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.service.EventEditingLocks;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventEditTarget;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.inventory.InventoryErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 관계자석(판매 제외 · 관계자 확보 수)을 바꾸는 흐름이 함께 쓰는 차례 — 권한 확인과 잠금(계정 → 주최자 → 행사, {@link EventEditingLocks}), 수정 범위,
 * 회차 고르기, 조작 기록. 재고 줄은 그 뒤에 부르는 쪽이 잠근다. <b>부르는 유스케이스의 트랜잭션 안에서 돈다.</b>
 * <p>
 * <b>전 회차</b>는 아직 끝나지 않은 회차다({@link EventSchedule#unfinishedSessions}, docs/99 E "재고 · 초대권") — 지난 회차의 관계자석을 뒤늦게 바꾸면
 * 끝난 회차의 기록이 달라지고, 지난 회차에 팔린 좌석 때문에 남은 회차까지 막힌다.
 */
@Component
class StaffSeatEditing {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final Clock clock;

    StaffSeatEditing(CheckStaffPermissionUseCase checkStaffPermissionUseCase, RecordStaffOperationUseCase recordStaffOperationUseCase,
            StaffAccountRepository staffAccountRepository, OrganizerRepository organizerRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.clock = clock;
    }

    /**
     * 권한을 확인하고 행사 줄까지 잠근 뒤 바꿀 회차를 정한다.
     *
     * @param chosenSessionIds 고른 회차. 비어 있으면 전 회차
     * @throws RuleViolationException 관계자석을 바꿀 수 없는 상태의 행사면, 바꿀 회차가 없으면({@link InventoryErrorCode#NO_SESSION_FOR_STAFF_SEATS}),
     *                                끝났거나 취소된 회차를 골랐으면({@link InventoryErrorCode#SESSION_FINISHED_FOR_STAFF_SEATS})
     */
    Locked lock(ActingStaff actingStaff, long eventId, Set<Long> chosenSessionIds) {
        StaffPermissionResult permission = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, new CheckStaffPermissionQuery(actingStaff, StaffAction.EDIT_EVENT));
        EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, eventId, clock)
                .requireEditable(EventEditTarget.EXCLUDED_SEATS);
        Instant now = clock.instant();
        EventSchedule schedule = scheduleRepository.findByEventId(eventId)
                .orElseThrow(() -> new RuleViolationException(InventoryErrorCode.NO_SESSION_FOR_STAFF_SEATS, "행사 " + eventId));
        return new Locked(permission, eventId, schedule, targetSessions(schedule, chosenSessionIds, now), chosenSessionIds.isEmpty(), now);
    }

    void record(Locked locked, String change) {
        String sessions = locked.allSessions() ? "전 회차" : locked.sessionIds().size() + "개 회차";
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(locked.permission(), StaffOperationTargetKind.EVENT, locked.eventId(),
                change + " · " + sessions, locked.now()));
    }

    private static List<Long> targetSessions(EventSchedule schedule, Set<Long> chosen, Instant now) {
        List<Long> unfinished = schedule.unfinishedSessions(now).stream().map(session -> session.id().orElseThrow()).toList();
        if (chosen.isEmpty()) {
            if (unfinished.isEmpty()) {
                throw new RuleViolationException(InventoryErrorCode.NO_SESSION_FOR_STAFF_SEATS, "행사 " + schedule.eventId());
            }
            return unfinished;
        }
        List<Long> sessionIds = chosen.stream().map(schedule::session).map(EventSession::id).map(id -> id.orElseThrow()).sorted().toList();
        if (!unfinished.containsAll(sessionIds)) {
            throw new RuleViolationException(InventoryErrorCode.SESSION_FINISHED_FOR_STAFF_SEATS,
                    "행사 " + schedule.eventId() + ", 고른 회차 " + sessionIds);
        }
        return sessionIds;
    }

    /**
     * 잠그고 읽은 것.
     *
     * @param permission  잠근 뒤 다시 확인한 권한 — 조작 기록에 남긴다
     * @param eventId     FOR UPDATE로 잠근 행사
     * @param schedule    행사 일정
     * @param sessionIds  바꿀 회차
     * @param allSessions 전 회차로 골랐는지
     * @param now         이 흐름의 지금 시각
     */
    record Locked(StaffPermissionResult permission, long eventId, EventSchedule schedule, List<Long> sessionIds, boolean allSessions,
            Instant now) {
    }
}
