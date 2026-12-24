package com.ticketon.application.inventory.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.inventory.port.in.GetStaffSeatsQuery;
import com.ticketon.application.inventory.port.in.GetStaffSeatsUseCase;
import com.ticketon.application.inventory.port.in.StaffSeatsResult;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 회차별 관계자석 보기 — 권한과 그 주최자의 행사인지 확인하고 일정 · 도면 · 재고를 스냅숏 하나로 읽는다. 일정을 아직 정하지 않았으면 회차가 없다. */
@Service
public class GetStaffSeatsService implements GetStaffSeatsUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final StaffSeatsReader reader;
    private final Clock clock;

    public GetStaffSeatsService(CheckStaffPermissionUseCase checkStaffPermissionUseCase, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, StaffSeatsReader reader, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.reader = reader;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StaffSeatsResult get(GetStaffSeatsQuery query) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(query.actingStaff(), StaffAction.EDIT_EVENT));
        eventRepository.findById(query.eventId())
                .filter(event -> permission.covers(event.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND,
                        "행사 " + query.eventId() + ", 주최자 " + permission.organizerId()));
        return scheduleRepository.findByEventId(query.eventId())
                .map(schedule -> reader.read(schedule, clock.instant()))
                .orElseGet(() -> new StaffSeatsResult(query.eventId(), List.of()));
    }
}
