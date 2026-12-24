package com.ticketon.domain.checkin;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.policy.RecordRetentionPolicy;
import java.time.Instant;

/**
 * 입장 기록의 보관 — 행사가 끝난 날부터 30일(docs/10 "검표 기록 보관"). 개인 동선이라 지나면 통째로 지우고 숫자만 남긴다.
 * <p>
 * 끝난 날은 {@link EventSchedule#retentionStartDate}다. 종료 시각을 비워 둔 회차도 그날 검표가 끝나므로 날짜로 센다. 개인정보라 "끝난 때를 모르면 남긴다"로 두지 않는다.
 */
public final class EntryRecordRetention {

    private EntryRecordRetention() {
    }

    /** 오늘(한국 날짜)이 보관 마지막 날을 지났는지. */
    public static boolean isPurgeDue(EventSchedule schedule, Instant now) {
        return schedule.retentionStartDate()
                .map(endedOn -> KoreanTime.toDate(now).isAfter(endedOn.plus(RecordRetentionPolicy.ENTRY_RECORD_RETENTION_AFTER_EVENT_END)))
                .orElse(false);
    }
}
