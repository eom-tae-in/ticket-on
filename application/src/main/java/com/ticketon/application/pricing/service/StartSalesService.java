package com.ticketon.application.pricing.service;

import com.ticketon.application.event.port.in.RecordChangeHistoryFirstVersionCommand;
import com.ticketon.application.event.port.in.RecordChangeHistoryFirstVersionUseCase;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.pricing.port.in.SalesStartGapResult;
import com.ticketon.application.pricing.port.in.StartSalesCommand;
import com.ticketon.application.pricing.port.in.StartSalesResult;
import com.ticketon.application.pricing.port.in.StartSalesUseCase;
import com.ticketon.application.organizer.port.out.OrganizerSuspensionRepository;
import com.ticketon.application.pricing.port.out.BundleProductRepository;
import com.ticketon.application.pricing.service.PricingEditing.LockedEvent;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.pricing.SalesStartGap;
import com.ticketon.domain.pricing.SalesStartReview;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매 시작 — 빠진 것은 {@link SalesStartReview}가 모으고 상태 전환은 {@link Event#startSales}가 한다. 묶음권까지 보므로 행사가 아니라 가격의
 * 서비스다.
 * <p>
 * <b>한 트랜잭션이다.</b> 행사 줄을 잠그고 읽으므로({@link PricingEditing}) 검증하는 사이 다른 운영진이 회차나 구역을 지울 수 없다. 저장 → 변경 이력
 * 첫 버전 → 조작 기록 순서로 남긴다. 신규 개설 차단(정지 1단계)은 정지 기능(#122)이 생기면 여기서 넘긴다 — 지금은 정지된 주최자가 없다.
 */
@Service
public class StartSalesService implements StartSalesUseCase {

    static final String OPERATION_SUMMARY = "판매 시작";

    private final PricingEditing editing;
    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final BundleProductRepository bundleProductRepository;
    private final OrganizerSuspensionRepository suspensionRepository;
    private final RecordChangeHistoryFirstVersionUseCase recordFirstVersionUseCase;

    public StartSalesService(PricingEditing editing, EventScheduleRepository scheduleRepository, FloorPlanRepository floorPlanRepository,
            BundleProductRepository bundleProductRepository, OrganizerSuspensionRepository suspensionRepository,
            RecordChangeHistoryFirstVersionUseCase recordFirstVersionUseCase) {
        this.editing = editing;
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.bundleProductRepository = bundleProductRepository;
        this.suspensionRepository = suspensionRepository;
        this.recordFirstVersionUseCase = recordFirstVersionUseCase;
    }

    @Override
    @Transactional
    public StartSalesResult start(StartSalesCommand command) {
        long eventId = command.eventId();
        LockedEvent locked = editing.lock(command.actingStaff(), eventId);
        Event event = locked.event();
        Optional<EventSchedule> schedule = scheduleRepository.findByEventId(eventId);
        if (event.status() == EventStatus.DRAFT) {
            List<SalesStartGap> gaps = SalesStartReview.gapsOf(event, schedule, floorPlanRepository.findByEventId(eventId),
                    bundleProductRepository.findByEventId(eventId), locked.now());
            if (!gaps.isEmpty()) {
                return new StartSalesResult(event.status(), gaps.stream().map(SalesStartGapResult::of).toList());
            }
        }
        event.startSales(schedule.orElseThrow(), suspensionRepository.findActive(event.organizerId()).isPresent(), locked.now());

        editing.saveEvent(locked);
        recordFirstVersionUseCase.record(new RecordChangeHistoryFirstVersionCommand(locked.permission(), eventId, locked.now()));
        editing.record(locked, OPERATION_SUMMARY);
        return new StartSalesResult(event.status(), List.of());
    }
}
