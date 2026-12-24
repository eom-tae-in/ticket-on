package com.ticketon.domain.booking;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.policy.RecordRetentionPolicy;
import java.time.Instant;

/** 예매 기록에서 누가 샀는지를 남겨 두는 기간 — 행사가 끝난 날부터 5년(docs/11 "법정 보존 기간이 지나면"). 지나면 관객과의 연결만 끊는다. */
public final class BookerRecordRetention {

    private BookerRecordRetention() {
    }

    /** 오늘(한국 날짜)이 보관 마지막 날을 지났는지. */
    public static boolean isSeparationDue(EventSchedule schedule, Instant now) {
        return schedule.retentionStartDate()
                .map(endedOn -> KoreanTime.toDate(now).isAfter(endedOn.plus(RecordRetentionPolicy.LEGAL_TRANSACTION_RECORD_RETENTION)))
                .orElse(false);
    }
}
