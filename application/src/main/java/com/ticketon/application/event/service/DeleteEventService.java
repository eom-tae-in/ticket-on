package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.in.DeleteEventCommand;
import com.ticketon.application.event.port.in.DeleteEventUseCase;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.EventTicketHistoryPort;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventTitle;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 행사 삭제 — 지울 수 있는지는 {@link Event#requireDeletable}이, 누가 지우는지는 {@link Event#deleteAction}이 정한다. 줄은 남기고 지운 시각만 적는다.
 * <p>
 * <b>한 트랜잭션이다.</b> 잠금 순서는 다른 행사 저장과 같다({@link EventEditingLocks}). 누가 지울 수 있는지는 상태에 달려서, 먼저 운영진인지 확인하고
 * 행사 줄을 잠근 뒤 그 상태의 권한을 다시 확인한다 — 지우는 사이에 다른 운영진이 판매를 시작해도 운영자가 지우지 못한다. 초대권 발권도 행사 줄을
 * 잠그므로 삭제와 겹치지 않는다.
 */
@Service
public class DeleteEventService implements DeleteEventUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final EventTicketHistoryPort ticketHistoryPort;
    private final Clock clock;

    public DeleteEventService(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            RecordStaffOperationUseCase recordStaffOperationUseCase, StaffAccountRepository staffAccountRepository,
            OrganizerRepository organizerRepository, EventRepository eventRepository, EventScheduleRepository scheduleRepository,
            EventTicketHistoryPort ticketHistoryPort, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.ticketHistoryPort = ticketHistoryPort;
        this.clock = clock;
    }

    /** 조작 기록의 요약 — "행사 삭제 · 새벽의 끝". 지운 뒤에는 목록에서 제목을 찾을 수 없어 함께 적는다. */
    static String operationSummary(EventTitle title) {
        return "행사 삭제 · " + title.value();
    }

    @Override
    @Transactional
    public void delete(DeleteEventCommand command) {
        StaffPermissionResult anyStaff = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, new CheckStaffPermissionQuery(command.actingStaff(), StaffAction.DELETE_EVENT_BEFORE_SALES_STARTED));
        Event event = EventEditingLocks.lockEvent(eventRepository, scheduleRepository, anyStaff, command.eventId(), clock);
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(command.actingStaff(), event.deleteAction()));
        event.requireDeletable(ticketHistoryPort.hadTicket(command.eventId()), ticketHistoryPort.isBeingBooked(command.eventId()));

        Instant now = clock.instant();
        eventRepository.delete(command.eventId(), now);
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission, StaffOperationTargetKind.EVENT, command.eventId(),
                operationSummary(event.basicInformation().title()), now));
    }
}
