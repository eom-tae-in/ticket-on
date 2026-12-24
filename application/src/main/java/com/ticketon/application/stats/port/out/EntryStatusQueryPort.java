package com.ticketon.application.stats.port.out;

import com.ticketon.application.stats.query.ForcedEntry;
import com.ticketon.application.stats.query.TicketlessEntryRow;
import com.ticketon.application.stats.query.TicketsToEnter;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 입장 현황 조회. 입장 기록이 지워진 회차의 목록은 비어 있다. */
public interface EntryStatusQueryPort {

    /**
     * 그 회차에 들어올 수 있던 티켓. 시작 전에 취소했거나 그날을 포기한 티켓은 뺀다. 시작한 뒤의 취소(공연 중단 등)는 이미 온 사람의 티켓이라 센다.
     */
    TicketsToEnter ticketsToEnter(long sessionId, Instant startsAt);

    /** 강제 통과한 건, 시각 순서대로. */
    List<ForcedEntry> findForcedEntries(long sessionId);

    /** 티켓 없이 입장한 건, 시각 순서대로. */
    List<TicketlessEntryRow> findTicketlessEntries(long sessionId);

    /** 지운 입구까지 그 행사의 입구 이름. 입구 id 순서다. */
    Map<Long, String> findEntranceNames(long eventId);
}
