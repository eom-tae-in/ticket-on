package com.ticketon.application.event.port.out;

import com.ticketon.application.event.query.OrganizerPageEvent;
import java.util.List;

/**
 * 주최자 페이지에 보이는 행사 — 나가는 포트. 링크 전용 · 암호 보호, 작성 중 · 삭제, 전부 취소된 행사는 없다. 일부 회차만 취소된 행사는
 * 있다(docs/01 "목록에 띄우지 않는 행사").
 */
public interface OrganizerPageEventQueryPort {

    /** 진행 중은 가까운 날짜부터, 지난 행사는 최근 것부터. 진행 중이 먼저다. */
    List<OrganizerPageEvent> findEvents(long organizerId);

    int countPastEvents(long organizerId);
}
