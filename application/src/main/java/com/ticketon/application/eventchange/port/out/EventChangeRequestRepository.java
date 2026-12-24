package com.ticketon.application.eventchange.port.out;

import com.ticketon.domain.eventchange.EventChangeRequest;
import java.util.List;
import java.util.Optional;

/** 연기 · 장소 변경 신청 저장소. 처리한 신청도 남는다. */
public interface EventChangeRequestRepository {

    /** @return id가 붙은 신청 */
    EventChangeRequest add(EventChangeRequest request);

    Optional<EventChangeRequest> findById(long requestId);

    /** 행사 줄을 잠근 뒤에 부른다. */
    Optional<EventChangeRequest> findByIdForUpdate(long requestId);

    /** 그 행사에서 승인을 기다리는 신청 — 신청한 순서대로. */
    List<EventChangeRequest> findPending(long eventId);

    /** 상태 · 처리 시각 · 반려 사유를 저장한다. */
    void updateStatus(EventChangeRequest closed);
}
