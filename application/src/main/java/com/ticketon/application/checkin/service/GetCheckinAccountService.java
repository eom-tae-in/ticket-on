package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.CheckinAccountResult;
import com.ticketon.application.checkin.port.in.GetCheckinAccountUseCase;
import com.ticketon.application.checkin.port.out.CheckinAccountRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.domain.checkin.CheckinHours;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetCheckinAccountService implements GetCheckinAccountUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final CheckinAccountRepository accountRepository;
    private final Clock clock;

    GetCheckinAccountService(CheckStaffPermissionUseCase checkStaffPermissionUseCase, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, CheckinAccountRepository accountRepository, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.accountRepository = accountRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public CheckinAccountResult get(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(actingStaff, StaffAction.MANAGE_CHECKIN_ACCOUNTS));
        Event event = eventRepository.findById(eventId)
                .filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId));
        boolean sessionToday = scheduleRepository.findByEventId(eventId)
                .map(schedule -> new CheckinHours(event, schedule).hasSessionToday(clock.instant()))
                .orElse(false);
        return new CheckinAccountResult(accountRepository.findByEventId(eventId).map(account -> account.loginId().value()).orElse(null),
                sessionToday);
    }
}
