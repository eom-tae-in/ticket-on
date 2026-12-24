package com.ticketon.application.eventchange.port.out;

import com.ticketon.domain.eventchange.SeatReassignment;
import java.util.List;
import java.util.OptionalLong;

/** 배치가 다른 곳으로 옮길 때 그리는 새 도면의 초안과, 승인한 뒤 남는 재배정표. */
public interface FloorPlanDraftRepository {

    /** 고치는 중인 초안 행사 — 신청했거나 승인된 초안은 아니다. 반려되거나 거둔 초안은 이어서 고친다. */
    OptionalLong findOpenDraft(long eventId);

    /** 그 행사의 초안으로 표시한다 — 행사 목록과 알림에서 빠진다. */
    void markDraft(long draftEventId, long eventId);

    void addReassignments(long eventId, long requestId, List<SeatReassignment> reassignments);

    /** 재배정표 — 옛 좌석 순. 승인하지 않은 신청이면 비어 있다. */
    List<SeatReassignment> findReassignments(long requestId);
}
