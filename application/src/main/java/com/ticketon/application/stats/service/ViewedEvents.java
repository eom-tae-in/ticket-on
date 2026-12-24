package com.ticketon.application.stats.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import org.springframework.stereotype.Component;

/** 현황을 볼 수 있는 운영진인지 확인하고 행사를 꺼낸다. */
@Component
class ViewedEvents {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;

    ViewedEvents(CheckStaffPermissionUseCase checkStaffPermissionUseCase, EventRepository eventRepository) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
    }

    Event find(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(new CheckStaffPermissionQuery(actingStaff, StaffAction.VIEW_STATUS));
        return eventRepository.findById(eventId)
                .filter(event -> permission.covers(event.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId));
    }
}
