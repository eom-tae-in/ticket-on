package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.CheckinDevice;
import com.ticketon.application.checkin.port.out.CheckinAccountRepository;
import com.ticketon.application.event.port.out.EventEntranceRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.domain.checkin.CheckinErrorCode;
import com.ticketon.domain.checkin.CheckinHours;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.organizer.StaffAction;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 검표 요청마다 기기의 자리를 확인한다 — 검표 계정은 자기 행사만, 운영진은 지금 소속된 주최자의 행사만 검표한다. 마지막 회차가 끝났으면 로그인해 있어도 막는다.
 */
@Component
class CheckinDesks {

    private final CheckinAccountRepository accountRepository;
    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final EventEntranceRepository entranceRepository;
    private final Clock clock;

    CheckinDesks(CheckinAccountRepository accountRepository, CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            EventRepository eventRepository, EventScheduleRepository scheduleRepository, EventEntranceRepository entranceRepository, Clock clock) {
        this.accountRepository = accountRepository;
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.entranceRepository = entranceRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CheckinDesk open(CheckinDevice device) {
        Event event = device.isStaff() ? staffEvent(device) : event(accountRepository.findById(device.account().id())
                .orElseThrow(() -> new IllegalStateException("로그인한 검표 계정이 없습니다: " + device.account().id()))
                .eventId());
        EventSchedule schedule = schedule(event);
        new CheckinHours(event, schedule).requireOpen(clock.instant());
        return new CheckinDesk(event, schedule, entranceRepository.findByEventId(schedule.eventId()), device.entranceId(),
                device.isStaff() ? device.account().id() : null);
    }

    /** @throws RuleViolationException 마지막 회차가 끝났으면({@link CheckinErrorCode#CHECKIN_CLOSED}) */
    @Transactional(readOnly = true)
    public void requireOpen(long eventId) {
        Event event = event(eventId);
        new CheckinHours(event, schedule(event)).requireOpen(clock.instant());
    }

    private Event staffEvent(CheckinDevice device) {
        CheckinDevice.StaffEvent chosen = device.staffEvent();
        if (chosen == null) {
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_EVENT_NOT_CHOSEN, "운영진 " + device.account().id());
        }
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(new ActingStaff(device.account(), chosen.organizerId()), StaffAction.CHECK_IN));
        Event event = event(chosen.eventId());
        if (!permission.covers(event.organizerId())) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + chosen.eventId() + ", 주최자 " + chosen.organizerId());
        }
        return event;
    }

    private Event event(long eventId) {
        return eventRepository.findById(eventId).orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId));
    }

    /** 회차 방식도 고르지 않은 행사면 회차 없는 일정으로 본다. */
    private EventSchedule schedule(Event event) {
        long eventId = event.id().orElseThrow();
        return scheduleRepository.findByEventId(eventId).orElseGet(() -> EventSchedule.timed(eventId));
    }
}
