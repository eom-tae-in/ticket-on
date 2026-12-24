package com.ticketon.application.eventchange.port.out;

import com.ticketon.domain.eventchange.OrganizerCancellation;
import java.util.List;
import java.util.Optional;

/** 주최자 취소 이력 저장소 — 나가는 포트. 관리자만 본다(docs/04 "행사 취소"). */
public interface OrganizerCancellationRepository {

    /** @return id가 붙은 이력 */
    OrganizerCancellation add(OrganizerCancellation cancellation);

    Optional<OrganizerCancellation> findById(long cancellationId);

    Optional<OrganizerCancellation> findByIdForUpdate(long cancellationId);

    /** 배상을 정한 결과를 저장한다. 나머지는 바뀌지 않는다. */
    void updateDecision(OrganizerCancellation cancellation);

    /** 그 행사의 취소 이력 — 오래된 것부터. */
    List<OrganizerCancellation> findByEventId(long eventId);

    /** 관리자가 아직 정하지 않은 배상이 있는지 — 있으면 정산을 완료할 수 없다(docs/11). */
    boolean existsAwaitingDecision(long eventId);
}
