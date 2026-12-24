package com.ticketon.application.ticket.port.out;

import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.SessionChange;
import java.time.Instant;
import java.util.Collection;
import java.util.Set;

/** 산 표에 공제 면제를 붙인 회차 변경 저장소. 고치거나 지우지 않는다. */
public interface SessionChangeRepository {

    /** @param eventId 바뀐 회차들의 행사 */
    void addAll(long eventId, Collection<SessionChange> changes);

    /** 그 회차들이 그 시각보다 뒤에 바뀐 까닭. */
    Set<DeductionExemptionCause> causesSince(Collection<Long> sessionIds, Instant since);
}
