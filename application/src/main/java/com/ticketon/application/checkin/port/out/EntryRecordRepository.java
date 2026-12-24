package com.ticketon.application.checkin.port.out;

import com.ticketon.domain.checkin.EntryRecord;
import com.ticketon.domain.checkin.PastEntry;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 입장 기록 저장소. 같은 티켓의 입장은 티켓 줄을 잠근 채 차례로 기록한다. */
public interface EntryRecordRepository {

    void add(EntryRecord entry);

    /** 그 티켓의 입장 기록 — 이른 것부터. 지운 입구도 이름이 나온다. */
    List<PastEntry> findByTicketId(long ticketId);

    /**
     * 티켓마다 들어간 회차. 들어간 적 없는 티켓은 없다. 행사가 끝나고 30일이 지나면 기록이 지워져 모두 비어 있다.
     */
    Map<Long, Set<Long>> findEnteredSessionIds(Collection<Long> ticketIds);
}
