package com.ticketon.domain.eventchange;

import com.ticketon.domain.policy.ProposedPolicy;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

/**
 * 연기 · 장소 변경 신청을 처리해야 하는 날 — 바뀌는 회차 가운데 가장 가까운 지금 날짜다. 그날이 지나면 옮길 수 없다.
 *
 * @param dueDate 오늘이거나 그 뒤
 */
public record EventChangeDeadline(LocalDate dueDate) {

    /** @param sessionDates 바뀌는 회차의 지금 날짜. 모두 지났으면 기한도 없다 */
    public static Optional<EventChangeDeadline> of(Collection<LocalDate> sessionDates, LocalDate today) {
        return sessionDates.stream().filter(date -> !date.isBefore(today)).min(Comparator.naturalOrder()).map(EventChangeDeadline::new);
    }

    public boolean isApproaching(LocalDate today) {
        return !dueDate.isAfter(today.plusDays(ProposedPolicy.EVENT_CHANGE_URGENT_DAYS));
    }
}
