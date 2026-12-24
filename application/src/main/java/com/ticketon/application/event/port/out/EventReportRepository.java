package com.ticketon.application.event.port.out;

import com.ticketon.domain.event.EventReport;
import java.util.List;

/** 신고 저장소(docs/01 "신고"). 지우지 않는다. */
public interface EventReportRepository {

    /** 저장한다. 같은 사람이 같은 행사를 같은 사유로 신고한 것이 아직 확인 중이면 저장하지 않고 false를 돌려준다. */
    boolean add(EventReport newReport);

    /** 확인을 기다리는 신고 — 받은 순서. */
    List<EventReport> findPending(long eventId);

    /** 처리할 때 — {@link #findPending}과 같고 줄을 잠근다. */
    List<EventReport> findPendingForUpdate(long eventId);

    /** 닫은 결과를 저장한다. */
    void update(EventReport closed);
}
