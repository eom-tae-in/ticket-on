package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.EventSalesResult;
import com.ticketon.application.event.port.in.GetEventSalesQuery;
import com.ticketon.application.event.port.in.GetEventSalesUseCase;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 행사의 판매 상태 조회 — 저장된 상태에 지금 시각을 반영해 보여 준다. 행사와 일정을 스냅숏 하나로 읽는다(REPEATABLE READ). */
@Service
public class GetEventSalesService implements GetEventSalesUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final Clock clock;

    public GetEventSalesService(CheckStaffPermissionUseCase checkStaffPermissionUseCase, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventSalesResult get(GetEventSalesQuery query) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(query.actingStaff(), StaffAction.VIEW_STATUS));
        Event event = eventRepository.findById(query.eventId())
                .filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND,
                        "행사 " + query.eventId() + ", 주최자 " + permission.organizerId()));
        return EventSalesResults.of(event, scheduleRepository.findByEventId(query.eventId()), clock.instant());
    }
}
