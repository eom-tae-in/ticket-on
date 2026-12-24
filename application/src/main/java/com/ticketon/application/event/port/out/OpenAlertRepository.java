package com.ticketon.application.event.port.out;

import com.ticketon.application.event.query.DueOpenAlert;
import com.ticketon.application.event.query.OpenAlertKey;
import com.ticketon.application.event.query.RequestedOpenAlert;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 오픈 알림 신청 저장소 — 나가는 포트. 행사와 관객마다 신청은 하나다. */
public interface OpenAlertRepository {

    /** 신청을 남긴다. 이미 있으면 그대로 둔다. */
    void add(long eventId, long audienceAccountId, Instant requestedAt);

    /** 아직 알리지 않은 신청을 지운다. */
    void remove(long eventId, long audienceAccountId);

    /** 아직 알리지 않은 신청이 있는지. */
    boolean isRequested(long eventId, long audienceAccountId);

    /** 아직 알리지 않았고 행사가 열리지 않은 신청. 먼저 열리는 것부터, 오픈 시각이 없으면 뒤로. */
    List<RequestedOpenAlert> findRequestedBy(long audienceAccountId);

    /** 신청한 사람 수. 이미 알린 신청도 센다. */
    int countRequests(long eventId);

    /** 이제 알릴 신청 — 행사가 판매 중이거나, 열리기 전에 취소 · 삭제된 것. 먼저 신청한 사람부터. */
    List<OpenAlertKey> findDue();

    /** 알릴 신청을 잠가 읽는다. 그사이 알렸거나 해제했거나, 다른 작업이 잡고 있으면 비어 있다. */
    Optional<DueOpenAlert> lockDue(OpenAlertKey key);

    void markSent(OpenAlertKey key, Instant sentAt);
}
