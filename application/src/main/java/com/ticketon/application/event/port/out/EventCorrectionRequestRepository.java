package com.ticketon.application.event.port.out;

import com.ticketon.domain.event.EventCorrectionRequest;
import java.util.List;
import java.util.Optional;

/** 관리자의 수정 요청 저장소(docs/01 "수정 요청"). 지우지 않는다. */
public interface EventCorrectionRequestRepository {

    /** 저장하고 id가 붙은 요청을 돌려준다. */
    EventCorrectionRequest add(EventCorrectionRequest newRequest);

    Optional<EventCorrectionRequest> findById(long requestId);

    Optional<EventCorrectionRequest> findByIdForUpdate(long requestId);

    /** 끝나지 않은 요청 — 요청한 순서. */
    List<EventCorrectionRequest> findOpen(long eventId);

    void update(EventCorrectionRequest changed);
}
