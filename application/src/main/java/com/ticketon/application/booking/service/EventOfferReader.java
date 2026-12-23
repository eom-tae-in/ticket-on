package com.ticketon.application.booking.service;

import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.inventory.port.out.RemainingSeatsQueryPort;
import com.ticketon.application.pricing.port.out.BundleProductRepository;
import com.ticketon.application.pricing.port.out.EarlyBirdRepository;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** 행사가 지금 파는 것을 읽는다. 부르는 쪽의 트랜잭션(스냅숏 하나)에서 돈다. */
@Component
class EventOfferReader {

    private final EventScheduleRepository scheduleRepository;
    private final FloorPlanRepository floorPlanRepository;
    private final BundleProductRepository bundleProductRepository;
    private final EarlyBirdRepository earlyBirdRepository;
    private final RemainingSeatsQueryPort remainingSeatsQueryPort;

    EventOfferReader(EventScheduleRepository scheduleRepository, FloorPlanRepository floorPlanRepository,
            BundleProductRepository bundleProductRepository, EarlyBirdRepository earlyBirdRepository,
            RemainingSeatsQueryPort remainingSeatsQueryPort) {
        this.scheduleRepository = scheduleRepository;
        this.floorPlanRepository = floorPlanRepository;
        this.bundleProductRepository = bundleProductRepository;
        this.earlyBirdRepository = earlyBirdRepository;
        this.remainingSeatsQueryPort = remainingSeatsQueryPort;
    }

    EventOffer read(Event event, Instant now) {
        long eventId = event.id().orElseThrow();
        EventSchedule schedule = scheduleRepository.findByEventId(eventId).orElse(null);
        List<Long> sessionIds = schedule == null ? List.of()
                : schedule.sessions().stream().map(EventSession::id).map(id -> id.orElseThrow()).toList();
        return new EventOffer(event, schedule, floorPlanRepository.findByEventId(eventId), bundleProductRepository.findByEventId(eventId),
                earlyBirdRepository.findByEventId(eventId), remainingSeatsQueryPort.remainingIn(sessionIds), now);
    }
}
