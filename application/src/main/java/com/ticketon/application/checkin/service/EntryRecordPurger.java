package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.out.EntryStatisticsRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.domain.checkin.EntryRecordRetention;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 행사 하나의 입장 기록을 보관 기간이 지났으면 숫자로 바꾸고 지운다. 행사 하나가 트랜잭션 하나라, 숫자 없이 기록만 사라지지 않는다. */
@Component
class EntryRecordPurger {

    private final EntryStatisticsRepository statisticsRepository;
    private final EventScheduleRepository scheduleRepository;

    EntryRecordPurger(EntryStatisticsRepository statisticsRepository, EventScheduleRepository scheduleRepository) {
        this.statisticsRepository = statisticsRepository;
        this.scheduleRepository = scheduleRepository;
    }

    /** @return 이번에 지웠는지 */
    @Transactional
    public boolean purgeIfExpired(long eventId, Instant now) {
        boolean due = scheduleRepository.findByEventId(eventId).filter(schedule -> EntryRecordRetention.isPurgeDue(schedule, now)).isPresent();
        if (due) {
            statisticsRepository.settleAndDeleteRecords(eventId);
        }
        return due;
    }
}
