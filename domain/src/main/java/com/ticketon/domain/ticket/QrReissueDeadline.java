package com.ticketon.domain.ticket;

import com.ticketon.domain.policy.ProposedPolicy;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

/**
 * QR 재발행 신청을 처리해야 하는 날 — 다음 관람일이다. 임박한 신청은 처리 목록에서 눈에 띄게 한다(docs/07 "며칠씩 방치되면 공연 당일이 됩니다").
 *
 * @param dueDate 다음 관람일. 관람일이 모두 지났으면 마지막 관람일
 */
public record QrReissueDeadline(LocalDate dueDate) {

    /** @param viewingDates 신청한 티켓의 관람일. 티켓이 모두 취소됐으면 비어 있고, 그러면 기한도 없다 */
    public static Optional<QrReissueDeadline> of(Collection<LocalDate> viewingDates, LocalDate today) {
        return viewingDates.stream().filter(date -> !date.isBefore(today)).min(Comparator.naturalOrder())
                .or(() -> viewingDates.stream().max(Comparator.naturalOrder()))
                .map(QrReissueDeadline::new);
    }

    public boolean isApproaching(LocalDate today) {
        return !dueDate.isAfter(today.plusDays(ProposedPolicy.QR_REISSUE_URGENT_DAYS));
    }
}
