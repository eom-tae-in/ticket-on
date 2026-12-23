package com.ticketon.application.booking.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.pricing.port.out.BundleProductRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventSchedule;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관객이 고르는 행사를 스냅숏 하나(REPEATABLE READ)로 읽는다. <b>선점을 고치는 트랜잭션보다 먼저, 따로 돈다</b> — 도면은 스냅숏 하나로 읽어야 하는데
 * 선점의 조건부 갱신은 READ COMMITTED여야 진 쪽이 오류가 아니라 "방금 다른 분이 선택했습니다"를 받는다. 읽은 뒤 주최자가 가격을 바꿨으면 관객이 방금 본
 * 가격으로 잠근다. 행사 줄을 잠그지 않아 주최자의 편집과 관객의 예매가 서로 기다리지 않는다.
 */
@Component
class EventForSaleReader {

    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final BundleProductRepository bundleProductRepository;

    EventForSaleReader(EventRepository eventRepository, EventScheduleRepository scheduleRepository, FloorPlanRepository floorPlanRepository,
            BundleProductRepository bundleProductRepository) {
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.bundleProductRepository = bundleProductRepository;
    }

    /** @throws NotFoundException 없거나 지운 행사면({@link EventErrorCode#EVENT_NOT_FOUND}) */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventForSale read(EventPublicAddress publicAddress) {
        return read(eventRepository.findByPublicAddress(publicAddress), "공개 주소");
    }

    /** @throws NotFoundException 없거나 지운 행사면({@link EventErrorCode#EVENT_NOT_FOUND}) */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventForSale read(long eventId) {
        return read(eventRepository.findById(eventId), "행사 " + eventId);
    }

    /** 일정이 없으면 회차 방식도 고르지 않은 작성 중 행사다 — 관객에게는 없는 행사다. */
    private EventForSale read(Optional<Event> found, String detail) {
        Event event = found.orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, detail));
        long eventId = event.id().orElseThrow();
        EventSchedule schedule = scheduleRepository.findByEventId(eventId)
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, detail + " — 일정 없음"));
        return new EventForSale(event, schedule, floorPlanRepository.findByEventId(eventId), bundleProductRepository.findByEventId(eventId));
    }
}
