package com.ticketon.application.eventchange.service;

import com.ticketon.common.TokenGenerator;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.event.service.FloorPlanCopy;
import com.ticketon.application.eventchange.port.in.DrawNewFloorPlanUseCase;
import com.ticketon.application.eventchange.port.in.NewFloorPlanResult;
import com.ticketon.application.eventchange.port.in.ReassignmentResult;
import com.ticketon.application.eventchange.port.out.FloorPlanDraftRepository;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.application.eventchange.service.FloorPlanReplacement.Proposal;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.eventchange.NewFloorPlan;
import com.ticketon.domain.organizer.StaffAction;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 새 배치도의 초안 — 이 행사에서 복사한 작성 중 행사에 그린다. 행사 만들기의 배치도 편집을 그대로 쓰고, 목록에는 보이지 않는다. */
@Service
public class DrawNewFloorPlanService implements DrawNewFloorPlanUseCase {

    private final EventChangeEditing editing;
    private final EventRepository eventRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final FloorPlanDraftRepository draftRepository;
    private final FloorPlanReplacement floorPlanReplacement;
    private final TokenGenerator tokenGenerator;

    DrawNewFloorPlanService(EventChangeEditing editing, EventRepository eventRepository, FloorPlanRepository floorPlanRepository,
            FloorPlanDraftRepository draftRepository, FloorPlanReplacement floorPlanReplacement, TokenGenerator tokenGenerator) {
        this.editing = editing;
        this.eventRepository = eventRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.draftRepository = draftRepository;
        this.floorPlanReplacement = floorPlanReplacement;
        this.tokenGenerator = tokenGenerator;
    }

    @Override
    @Transactional
    public long start(ActingStaff actingStaff, long eventId) {
        Target target = editing.lock(actingStaff, eventId, StaffAction.REQUEST_VENUE_CHANGE);
        NewFloorPlan.requireBeforeFirstSession(target.schedule(), target.now());
        OptionalLong open = draftRepository.findOpenDraft(eventId);
        if (open.isPresent()) {
            return open.getAsLong();
        }
        Event draft = eventRepository.add(target.event().duplicate(
                EventPublicAddress.issue(tokenGenerator.urlSafe(EventPublicAddress.LENGTH)), null, target.now()));
        long draftEventId = draft.id().orElseThrow();
        draftRepository.markDraft(draftEventId, eventId);
        FloorPlanCopy.save(floorPlanRepository, floorPlanRepository.findByEventId(eventId), draftEventId, target.now());
        return draftEventId;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public NewFloorPlanResult preview(ActingStaff actingStaff, long eventId) {
        Target target = editing.read(actingStaff, eventId, StaffAction.REQUEST_VENUE_CHANGE);
        OptionalLong open = draftRepository.findOpenDraft(eventId);
        if (open.isEmpty()) {
            return NewFloorPlanResult.notStarted();
        }
        long draftEventId = open.getAsLong();
        FloorPlan drawn = floorPlanRepository.findByEventId(draftEventId);
        if (!floorPlanRepository.findByEventId(eventId).hasSameZonesAs(drawn)) {
            return new NewFloorPlanResult(draftEventId, false, ReassignmentResult.none(), List.of());
        }
        Proposal proposal = floorPlanReplacement.propose(target.schedule(), draftEventId, Map.of());
        return new NewFloorPlanResult(draftEventId, true, FloorPlanReplacement.resultOf(target.schedule(), proposal),
                FloorPlanReplacement.seatsByZone(drawn));
    }
}
