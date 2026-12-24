package com.ticketon.domain.event;

import com.ticketon.domain.policy.ProposedPolicy;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

/**
 * 신고를 확인해야 하는 날 — 다음 관람일이다. 공연이 가까운 신고부터 본다(docs/12 "관리자 대상 — 공연 임박 건 강조").
 *
 * @param dueDate 오늘이거나 그 뒤
 */
public record EventReportDeadline(LocalDate dueDate) {

    /** @param sessionDates 취소하지 않은 회차의 날짜. 모두 지났으면 기한도 없다 */
    public static Optional<EventReportDeadline> of(Collection<LocalDate> sessionDates, LocalDate today) {
        return sessionDates.stream().filter(date -> !date.isBefore(today)).min(Comparator.naturalOrder()).map(EventReportDeadline::new);
    }

    public boolean isApproaching(LocalDate today) {
        return !dueDate.isAfter(today.plusDays(ProposedPolicy.EVENT_REPORT_URGENT_DAYS));
    }
}
