package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookerSeparationRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.domain.booking.BookerRecordRetention;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 행사 하나의 예매와 관객의 연결 끊기 — 행사마다 트랜잭션을 나눈다. */
@Component
class ExpiredBookerSeparator {

    private final BookerSeparationRepository separationRepository;
    private final EventScheduleRepository scheduleRepository;

    ExpiredBookerSeparator(BookerSeparationRepository separationRepository, EventScheduleRepository scheduleRepository) {
        this.separationRepository = separationRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @Transactional
    public boolean separateIfExpired(long eventId, Instant now) {
        boolean due = scheduleRepository.findByEventId(eventId).filter(schedule -> BookerRecordRetention.isSeparationDue(schedule, now)).isPresent();
        if (due) {
            separationRepository.separateBookers(eventId, now);
        }
        return due;
    }
}
