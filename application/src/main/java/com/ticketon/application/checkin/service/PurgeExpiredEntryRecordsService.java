package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.PurgeExpiredEntryRecordsUseCase;
import com.ticketon.application.checkin.port.out.EntryStatisticsRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 한 행사가 실패해도 나머지는 지운다. 실패한 행사는 다음 날 다시 돈다. */
@Service
public class PurgeExpiredEntryRecordsService implements PurgeExpiredEntryRecordsUseCase {

    private final EntryStatisticsRepository statisticsRepository;
    private final EntryRecordPurger purger;
    private final Clock clock;

    PurgeExpiredEntryRecordsService(EntryStatisticsRepository statisticsRepository, EntryRecordPurger purger, Clock clock) {
        this.statisticsRepository = statisticsRepository;
        this.purger = purger;
        this.clock = clock;
    }

    @Override
    public List<Long> purgeExpiredEntryRecords() {
        Instant now = clock.instant();
        List<Long> purged = new ArrayList<>();
        IllegalStateException failed = null;
        for (long eventId : statisticsRepository.findEventIdsWithRecords()) {
            try {
                if (purger.purgeIfExpired(eventId, now)) {
                    purged.add(eventId);
                }
            } catch (RuntimeException failure) {
                if (failed == null) {
                    failed = new IllegalStateException("보관 기간이 지난 입장 기록을 지우지 못한 행사가 있습니다");
                }
                failed.addSuppressed(new IllegalStateException("행사 " + eventId, failure));
            }
        }
        if (failed != null) {
            throw failed;
        }
        return List.copyOf(purged);
    }
}
