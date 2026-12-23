package com.ticketon.application.pricing.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.pricing.port.in.GetSalesStartGapsQuery;
import com.ticketon.application.pricing.port.in.GetSalesStartGapsUseCase;
import com.ticketon.application.pricing.port.in.SalesStartGapResult;
import com.ticketon.application.pricing.port.out.BundleProductRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.pricing.SalesStartReview;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매 시작 전 검토 — [판매 시작]과 같은 검증({@link SalesStartReview})을 저장 없이 돌린다. 여러 표를 잠그지 않고 읽으므로 스냅숏 하나로
 * 읽는다(REPEATABLE READ, {@link GetPricingStepService}와 같다).
 */
@Service
public class GetSalesStartGapsService implements GetSalesStartGapsUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final BundleProductRepository bundleProductRepository;
    private final Clock clock;

    public GetSalesStartGapsService(CheckStaffPermissionUseCase checkStaffPermissionUseCase, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, FloorPlanRepository floorPlanRepository,
            BundleProductRepository bundleProductRepository, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.bundleProductRepository = bundleProductRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<SalesStartGapResult> get(GetSalesStartGapsQuery query) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(query.actingStaff(), StaffAction.EDIT_EVENT));
        long eventId = query.eventId();
        Event event = eventRepository.findById(eventId)
                .filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND,
                        "행사 " + eventId + ", 주최자 " + permission.organizerId()));
        return SalesStartReview.gapsOf(event, scheduleRepository.findByEventId(eventId), floorPlanRepository.findByEventId(eventId),
                bundleProductRepository.findByEventId(eventId), clock.instant()).stream().map(SalesStartGapResult::of).toList();
    }
}
