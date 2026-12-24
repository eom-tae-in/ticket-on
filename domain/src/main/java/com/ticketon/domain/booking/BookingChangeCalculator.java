package com.ticketon.domain.booking;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.BookingSettings;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.pricing.BookingPrice;
import com.ticketon.domain.pricing.CarriedCoupon;
import com.ticketon.domain.pricing.Discount;
import com.ticketon.domain.pricing.TicketBeforeDiscount;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * 한 행사의 티켓을 다른 자리 · 회차로 바꿀 때의 계산(docs/08 "예매 변경").
 * <ul>
 *   <li><b>환불은 지금 취소하는 것과 같다</b>({@link TicketRefundCalculator}). 공제율은 <b>항상 기존 회차 기준</b>이다 — 유리할 때만 기존 기준으로 하면
 *       임박한 공연을 먼 공연으로 바꿔 공제를 피한다.</li>
 *   <li><b>새 티켓은 지금 가격</b>이다. 조기예매가 끝났으면 정가이고, 쿠폰은 따라간다({@link CarriedCoupon}).</li>
 *   <li><b>출연자 변경 배상은 붙지 않는다</b> — 그 회차를 포기하고 취소할 때만 붙는다. 면제는 공제에만 적용된다.</li>
 * </ul>
 * 새로 고른 회차를 예매할 수 있는지(판매 중 · 이용 정지 · 매수 제한)는 {@link BookingEligibilityJudge}가 본다.
 */
public final class BookingChangeCalculator {

    private final BookingSettings bookingSettings;
    private final EventSchedule schedule;
    private final TicketRefundCalculator refundCalculator;

    public BookingChangeCalculator(BookingSettings bookingSettings, CancellationPolicy policy, EventSchedule schedule) {
        this.bookingSettings = Objects.requireNonNull(bookingSettings, "bookingSettings");
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.refundCalculator = new TicketRefundCalculator(policy, schedule);
    }

    /**
     * 그 티켓을 변경할 수 없는 까닭 — 변경할 수 있으면 비어 있다. 기한은 가진 티켓의 회차가 예매를 닫을 때까지라 취소보다 짧다(docs/08 "규칙").
     *
     * @param hasEntryRecord 입장 기록이 하나라도 있는지
     * @throws IllegalArgumentException 초대권 티켓이면 — 예매 건이 없어 변경할 것이 없다
     */
    public Optional<BookingErrorCode> refusalOf(Ticket ticket, boolean hasEntryRecord, Instant now) {
        Optional<BookingErrorCode> refundRefusal = refundCalculator.refusalOf(ticket, hasEntryRecord, now);
        if (ticket.isCancelled()) {
            return refundRefusal;
        }
        if (ticket.isBundle()) {
            return Optional.of(BookingErrorCode.BUNDLE_NOT_CHANGEABLE);
        }
        if (hasEntryRecord) {
            return Optional.of(BookingErrorCode.CHANGE_AFTER_ENTRY);
        }
        boolean closed = !now.isBefore(schedule.timesOf(schedule.session(ticket.sessionIds().getFirst())).bookingClosesAt(bookingSettings));
        return closed || refundRefusal.isPresent() ? Optional.of(BookingErrorCode.CHANGE_CLOSED) : Optional.empty();
    }

    /**
     * 그 티켓을 바꿀 때 돌려받는 돈 — 새 자리를 고르기 전에 보인다. 배상은 붙지 않는다.
     *
     * @throws RuleViolationException 변경할 수 없는 티켓이면 — 까닭은 {@link #refusalOf}
     */
    public TicketRefund refundOf(Ticket replaced, Instant purchasedAt, Instant now) {
        refusalOf(replaced, false, now).ifPresent(reason -> {
            throw new RuleViolationException(reason, "티켓 " + replaced.number());
        });
        return refundCalculator.refundOf(replaced, purchasedAt, false, now).withoutCompensation();
    }

    /**
     * 티켓 한 장을 새 자리로 바꾸는 계산.
     *
     * @param replaced     바꿀 티켓. 입장 기록이 없어야 한다
     * @param purchasedAt  그 티켓을 산 시각
     * @param newTicket    새 자리의 지금 가격과, 새 자리가 받은 조기예매
     * @param usedDiscount 그 예매 건이 쿠폰을 쓴 때의 할인. 쓰지 않았으면 비어 있다
     * @throws RuleViolationException 변경할 수 없는 티켓이면 — 까닭은 {@link #refusalOf}
     */
    public BookingChange.ChangedTicket change(Ticket replaced, Instant purchasedAt, TicketBeforeDiscount newTicket,
            Optional<Discount> usedDiscount, Instant now) {
        TicketRefund refund = refundOf(replaced, purchasedAt, now);
        TicketPrice paid = replaced.price().orElseThrow();
        return new BookingChange.ChangedTicket(replaced, refund, BookingPrice.ofChangedTicket(newTicket, CarriedCoupon.from(paid, usedDiscount)));
    }
}
