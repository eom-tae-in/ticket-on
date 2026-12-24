package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.in.EventCorrectionsUseCase;
import com.ticketon.application.event.port.out.EventCorrectionRequestRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventCorrectionRequest;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventCorrectionsService implements EventCorrectionsUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final EventCorrectionRequestRepository correctionRepository;
    private final Clock clock;

    EventCorrectionsService(CheckStaffPermissionUseCase checkStaffPermissionUseCase, RecordStaffOperationUseCase recordStaffOperationUseCase,
            StaffAccountRepository staffAccountRepository, OrganizerRepository organizerRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, EventCorrectionRequestRepository correctionRepository, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.correctionRepository = correctionRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventCorrectionRequest> open(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(new CheckStaffPermissionQuery(actingStaff, StaffAction.VIEW_STATUS));
        eventRepository.findById(eventId).filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND,
                        "행사 " + eventId + ", 주최자 " + permission.organizerId()));
        return correctionRepository.findOpen(eventId);
    }

    @Override
    @Transactional
    public void fix(ActingStaff actingStaff, long eventId, long correctionId) {
        StaffPermissionResult permission = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, new CheckStaffPermissionQuery(actingStaff, StaffAction.EDIT_EVENT));
        EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, eventId, clock);
        EventCorrectionRequest correction = correctionRepository.findByIdForUpdate(correctionId)
                .filter(found -> found.eventId() == eventId)
                .orElseThrow(() -> new NotFoundException(EventErrorCode.CORRECTION_NOT_FOUND, "수정 요청 " + correctionId));
        Instant now = clock.instant();
        correction.fix(now);
        correctionRepository.update(correction);
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission, StaffOperationTargetKind.EVENT, eventId,
                "관리자 요청 수정 완료: " + correction.target().label(), now));
    }
}
