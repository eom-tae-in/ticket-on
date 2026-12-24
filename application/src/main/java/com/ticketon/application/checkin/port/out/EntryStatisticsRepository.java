package com.ticketon.application.checkin.port.out;

import com.ticketon.application.checkin.query.SessionEntryCounts;
import java.util.List;

/** 입장 집계 — 지우기 전에는 입장 기록에서 세고, 지운 뒤에는 확정해 둔 숫자를 읽는다. */
public interface EntryStatisticsRepository {

    SessionEntryCounts countsOf(long sessionId);

    /** 입장 기록이나 티켓 없는 입장 기록이 남아 있는 행사. */
    List<Long> findEventIdsWithRecords();

    /** 그 행사의 회차마다 숫자를 확정하고 기록을 모두 지운다. */
    void settleAndDeleteRecords(long eventId);
}
