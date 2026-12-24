package com.ticketon.application.checkin.port.in;

import java.util.List;

/** 행사가 끝나고 30일이 지난 입장 기록과 티켓 없는 입장 기록을 숫자만 남기고 지운다. 다시 불러도 안전하다. */
public interface PurgeExpiredEntryRecordsUseCase {

    /**
     * @return 이번에 지운 행사 id
     * @throws IllegalStateException 지우지 못한 행사가 있으면 — 나머지 행사는 지운 뒤에 던진다
     */
    List<Long> purgeExpiredEntryRecords();
}
