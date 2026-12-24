package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetSeatHoldQuery;
import com.ticketon.application.booking.port.in.GetSeatHoldUseCase;
import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 선점 조회 — 시간이 끝났으면 정리 작업이 아직 돌지 않았어도 만료로 답한다. */
@Service
public class GetSeatHoldService implements GetSeatHoldUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventRepository eventRepository;
    private final Clock clock;

    GetSeatHoldService(OwnSeatHoldReader ownSeatHoldReader, EventRepository eventRepository, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SeatHoldResult get(GetSeatHoldQuery query) {
        SeatHold hold = ownSeatHoldReader.read(query.account(), query.holdId());
        Instant now = clock.instant();
        hold.requireActiveAt(now);
        return SeatHoldResults.of(hold, eventOf(hold), now);
    }

    /** 자리를 고르기 전에는 주최자가 행사를 지울 수 있다. */
    private Event eventOf(SeatHold hold) {
        return eventRepository.findById(hold.eventId())
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + hold.eventId()));
    }
}
