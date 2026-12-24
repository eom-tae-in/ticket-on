package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.in.ApplySeatingTemplateCommand;
import com.ticketon.application.event.port.in.ApplySeatingTemplateUseCase;
import com.ticketon.application.event.port.in.FloorPlanResult;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.SeatBlock;
import com.ticketon.domain.event.SeatBlockAdded;
import com.ticketon.domain.event.SeatBlockRemoved;
import com.ticketon.domain.event.SeatingTemplate;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 좌석 템플릿으로 시작하기(위저드 3단계 배치도 에디터) — 지우고 얹는 규칙은 {@link Event#applySeatingTemplate}이 갖고, 여기서는 권한을 확인하고 줄을 잠가
 * 읽은 뒤 도면 · 행사를 저장하고, 지운 블록과 얹은 블록을 재고에 알리고({@link SeatBlockRemoved}, {@link SeatBlockAdded}), 조작 기록을 한 줄 남긴다.
 * <p>
 * <b>한 트랜잭션이다.</b> 잠금 순서와 재확인은 블록 얹기와 같다({@link EventEditingLocks}). 블록 하나라도 얹지 못하면 지운 것도 되돌려진다.
 */
@Service
public class ApplySeatingTemplateService implements ApplySeatingTemplateUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public ApplySeatingTemplateService(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            RecordStaffOperationUseCase recordStaffOperationUseCase, StaffAccountRepository staffAccountRepository,
            OrganizerRepository organizerRepository, EventRepository eventRepository, EventScheduleRepository scheduleRepository,
            FloorPlanRepository floorPlanRepository, ApplicationEventPublisher eventPublisher, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /** 조작 기록의 요약 — "좌석 템플릿 · 소극장형 (3단계)". */
    static String operationSummary(SeatingTemplate template) {
        return "좌석 템플릿 · " + template.displayName() + " (3단계)";
    }

    @Override
    @Transactional
    public FloorPlanResult apply(ApplySeatingTemplateCommand command) {
        Instant now = clock.instant();
        StaffPermissionResult permission = lockOrganizer(new CheckStaffPermissionQuery(command.actingStaff(), StaffAction.EDIT_EVENT));
        Event event = EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, command.eventId(), clock);
        FloorPlan floorPlan = floorPlanRepository.findByEventId(command.eventId());

        List<SeatBlock> removed = event.applySeatingTemplate(floorPlan, command.template(), command.replaceBlocks(), now);
        FloorPlan saved = floorPlanRepository.save(floorPlan, now);
        eventRepository.save(event);
        removed.forEach(block -> eventPublisher.publishEvent(SeatBlockRemoved.of(command.eventId(), block)));
        saved.blocks().forEach(block -> eventPublisher.publishEvent(SeatBlockAdded.of(command.eventId(), block)));
        if (!removed.isEmpty() || !saved.blocks().isEmpty()) {
            recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission, StaffOperationTargetKind.EVENT,
                    command.eventId(), operationSummary(command.template()), now));
        }
        return FloorPlanResults.of(saved);
    }

    private StaffPermissionResult lockOrganizer(CheckStaffPermissionQuery query) {
        return EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository, organizerRepository, query);
    }
}
