package com.ticketon.application.settlement.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.eventchange.port.out.OrganizerCancellationRepository;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.settlement.port.in.EventSettlementResult;
import com.ticketon.application.settlement.port.in.EventSettlementResult.State;
import com.ticketon.application.settlement.port.in.GetEventSettlementUseCase;
import com.ticketon.application.settlement.port.out.OrganizerReceivableRepository;
import com.ticketon.application.settlement.port.out.SettlementQueryPort;
import com.ticketon.application.settlement.port.out.SettlementRepository;
import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.application.settlement.query.SettlementTotals;
import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.OrganizerReceivable;
import com.ticketon.domain.settlement.Settlement;
import com.ticketon.domain.settlement.SettlementDeadline;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 주최자 정산 화면. 끝나기 전에도 지금까지의 금액과, 일정으로 어림한 예정일을 보여 준다. */
@Service
public class EventSettlementService implements GetEventSettlementUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final SettlementQueryPort settlementQueryPort;
    private final SettlementRepository settlementRepository;
    private final OrganizerReceivableRepository receivableRepository;
    private final OrganizerCancellationRepository cancellationRepository;
    private final BusinessDayCalculator businessDayCalculator;

    EventSettlementService(CheckStaffPermissionUseCase checkStaffPermissionUseCase, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, SettlementQueryPort settlementQueryPort, SettlementRepository settlementRepository,
            OrganizerReceivableRepository receivableRepository, OrganizerCancellationRepository cancellationRepository,
            BusinessDayCalculator businessDayCalculator) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.settlementQueryPort = settlementQueryPort;
        this.settlementRepository = settlementRepository;
        this.receivableRepository = receivableRepository;
        this.cancellationRepository = cancellationRepository;
        this.businessDayCalculator = businessDayCalculator;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventSettlementResult get(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(actingStaff, StaffAction.VIEW_SETTLEMENT));
        Event event = eventRepository.findById(eventId).filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId));
        EventSchedule schedule = scheduleRepository.findByEventId(eventId).orElseGet(() -> EventSchedule.timed(eventId));
        SettlementTotals totals = settlementQueryPort.totalsOf(eventId);
        Money openReceivable = OrganizerReceivable.totalOf(receivableRepository.findOpenByOrganizerId(event.organizerId()));
        Optional<ClosedEvent> closed = settlementQueryPort.findClosed(eventId);
        Optional<Settlement> settlement = settlementRepository.findByEventId(eventId);
        State state = settlement.isPresent() ? State.COMPLETED : closed.isPresent() ? State.PENDING : State.BEFORE_END;
        LocalDate dueDate = closed.map(ClosedEvent::endedOn)
                .or(() -> schedule.eventEndsAt().map(KoreanTime::toDate))
                .map(endedOn -> SettlementDeadline.of(endedOn, businessDayCalculator).dueDate())
                .orElse(null);
        List<LocalDate> dates = schedule.dates().stream().map(EventDate::date).sorted().toList();
        return new EventSettlementResult(state, dueDate, settlement.map(Settlement::completedAt).orElse(null),
                closed.map(ClosedEvent::cancelled).orElse(false), dates.isEmpty() ? null : dates.getFirst(),
                dates.isEmpty() ? null : dates.getLast(), totals,
                settlement.map(Settlement::amounts).orElseGet(() -> totals.amounts(openReceivable)), settlementQueryPort.deductionsOf(eventId),
                settlementQueryPort.salesOf(eventId), cancellationRepository.existsAwaitingDecision(eventId), openReceivable);
    }
}
