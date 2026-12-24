package com.ticketon.domain.booking;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.policy.Percent;
import com.ticketon.domain.policy.TimePolicy;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 한 행사의 티켓을 관객이 취소할 때의 환불 계산 — 취소할 수 있는지와 얼마를 돌려주는지(docs/08 "법적 기준" · "취소"). 변경에서 기존 티켓을
 * 환불하는 계산도 같다("변경 = 취소 + 재예매").
 * <p>
 * <b>관객 취소의 규칙이다.</b> 주최자가 회차 · 행사를 취소하거나 묶음권 하루를 돌려줄 때는 공제가 없고 입장 기록도 보지 않으므로 이 계산을 쓰지
 * 않는다(docs/08 "주최자 귀책").
 * <p>
 * 기준 시각은 인자로 받는다. 관객이 직접 취소하면 지금이고, <b>관리자 대신 취소면 문의 메일이 도착한 시각</b>이다 — 관리자가 언제 처리하든 금액이
 * 같다(docs/08 "관리자 대신 취소").
 * <p>
 * 공제율은 이 순서로 정한다.
 * <ol>
 *   <li>공제 면제가 붙은 티켓 → 0%. 언제 취소해도 같다(docs/04 "공제 면제").</li>
 *   <li>산 지 24시간 이내이고 관람일 3일 전까지 → 0%(예매 직후 예외).</li>
 *   <li>그 밖에는 행사 취소 규정의 구간({@link CancellationPolicy#deductionRateOn}).</li>
 * </ol>
 */
public final class TicketRefundCalculator {

    private static final Percent NO_DEDUCTION = Percent.of(0);

    /** 금액이 높은 티켓 먼저. 금액이 같으면 나중 순번부터라 "2매 중 1매 취소"에 0091-2가 빠지고 0091-1이 남는다. */
    private static final Comparator<Ticket> MOST_EXPENSIVE_FIRST = Comparator.comparing(Ticket::refundBaseAmount)
            .thenComparing(Ticket::sequence)
            .reversed();

    private final CancellationPolicy policy;
    private final EventSchedule schedule;

    /**
     * @param policy   그 행사의 취소 규정 — 예매가 열린 뒤에는 바뀌지 않아 예매 시점의 규정과 같다
     * @param schedule 그 행사의 지금 일정 — 취소된 회차와 회차 시각을 읽는다
     */
    public TicketRefundCalculator(CancellationPolicy policy, EventSchedule schedule) {
        this.policy = Objects.requireNonNull(policy, "policy");
        this.schedule = Objects.requireNonNull(schedule, "schedule");
    }

    /**
     * 그 티켓을 취소할 수 없는 까닭 — 취소할 수 있으면 비어 있다. 묶음권은 전체 취소만 있으므로 티켓 단위로 본다.
     *
     * @param hasEntryRecord 입장 기록이 하나라도 있는지 — 묶음권은 어느 날이든
     * @param at             취소 기준 시각
     * @throws IllegalArgumentException 초대권 티켓이면 — 결제가 없어 취소 · 환불도 없다(회수는 주최자가 한다)
     */
    public Optional<BookingErrorCode> refusalOf(Ticket ticket, boolean hasEntryRecord, Instant at) {
        Objects.requireNonNull(ticket, "ticket");
        Objects.requireNonNull(at, "at");
        if (!ticket.parent().isBooking()) {
            throw new IllegalArgumentException("초대권 티켓은 환불하지 않습니다: 티켓 " + ticket.number());
        }
        if (ticket.isCancelled()) {
            return Optional.of(BookingErrorCode.TICKET_CANCELLED_ALREADY);
        }
        if (hasEntryRecord) {
            return Optional.of(BookingErrorCode.CANCELLATION_AFTER_ENTRY);
        }
        return firstRemainingSession(ticket)
                .filter(times -> at.isBefore(cancellationClosesAt(times, ticket.isCompensatedOnCancel())))
                .isPresent() ? Optional.empty() : Optional.of(BookingErrorCode.CANCELLATION_CLOSED);
    }

    /**
     * 그 티켓을 취소할 때의 환불.
     *
     * @param purchasedAt    그 티켓을 산 시각. 변경으로 생긴 티켓은 변경해 결제한 시각이다 — 변경은 취소 후 재예매와 같다
     * @param hasEntryRecord 입장 기록이 하나라도 있는지
     * @param at             취소 기준 시각
     * @throws RuleViolationException   취소할 수 없는 티켓이면 — 까닭은 {@link #refusalOf}
     * @throws IllegalArgumentException 초대권 티켓이면
     */
    public TicketRefund refundOf(Ticket ticket, Instant purchasedAt, boolean hasEntryRecord, Instant at) {
        Objects.requireNonNull(purchasedAt, "purchasedAt");
        refusalOf(ticket, hasEntryRecord, at).ifPresent(reason -> {
            throw new RuleViolationException(reason, "티켓 " + ticket.number() + ", 기준 시각 " + at);
        });
        LocalDate viewingDate = firstRemainingSession(ticket).orElseThrow().date();
        long daysBefore = KoreanTime.daysUntil(at, viewingDate);
        return TicketRefund.of(viewingDate, daysBefore, deductionRate(ticket, purchasedAt, at, daysBefore), ticket.refundBaseAmount(),
                ticket.isCompensatedOnCancel());
    }

    /**
     * 수량형에서 그 매수만큼 취소할 티켓 — <b>금액이 높은 티켓부터</b>다(docs/08 "부분 취소"). 관객이 고를 수 없으니 불리하지 않은 쪽으로 정하고, 화면도
     * "금액이 높은 티켓부터 취소됩니다"라고 알린다.
     *
     * @param cancellable 같은 구역 · 같은 회차의, 취소할 수 있는 티켓들
     * @throws IllegalArgumentException 매수가 1보다 작거나 취소할 수 있는 티켓보다 많으면
     */
    public static List<Ticket> mostExpensiveFirst(List<Ticket> cancellable, int count) {
        if (count < 1 || count > cancellable.size()) {
            throw new IllegalArgumentException("취소할 매수는 1 이상 " + cancellable.size() + " 이하여야 합니다: " + count);
        }
        return cancellable.stream().sorted(MOST_EXPENSIVE_FIRST).limit(count).toList();
    }

    private Percent deductionRate(Ticket ticket, Instant purchasedAt, Instant at, long daysBefore) {
        if (ticket.isExemptFromDeduction() || isRightAfterBooking(purchasedAt, at, daysBefore)) {
            return NO_DEDUCTION;
        }
        return policy.deductionRateOn(daysBefore);
    }

    private static boolean isRightAfterBooking(Instant purchasedAt, Instant at, long daysBefore) {
        return !at.isAfter(purchasedAt.plus(TimePolicy.FULL_REFUND_PERIOD_AFTER_BOOKING))
                && daysBefore >= TimePolicy.FULL_REFUND_AFTER_BOOKING_MINIMUM_DAYS_BEFORE;
    }

    /**
     * 남아 있는 회차(취소되거나 포기한 날은 뺀다) 중 가장 이른 것의 시각 — 공제 기준일과 취소 마감이 함께 이 회차를 본다(docs/08 "부분 취소"의 표).
     * 남은 회차가 없으면 비어 있다.
     */
    private Optional<SessionTimes> firstRemainingSession(Ticket ticket) {
        return ticket.sessions().stream()
                .filter(session -> !session.isForfeited())
                .map(TicketSession::sessionId)
                .map(schedule::session)
                .filter(session -> !session.isCancelled())
                .map(this::timesOf)
                .min(Comparator.comparing(SessionTimes::startsAt));
    }

    private SessionTimes timesOf(EventSession session) {
        return schedule.timesOf(session);
    }

    /**
     * 취소 마감 — 이 순간부터 취소할 수 없다(docs/08 "취소 마감"). 회차형은 시작, 종일형은 "시작"이 없어 그날 0시(전날 자정)다. 출연자 변경 권리가
     * 붙은 종일형 티켓은 <b>그날 입장하기 전까지</b>라 운영 종료로 늦춰진다(docs/08 "출연자 변경") — 입장했는지는 입장 기록이 막는다.
     */
    private static Instant cancellationClosesAt(SessionTimes times, boolean performerChanged) {
        if (times.mode() == SessionMode.TIMED) {
            return times.startsAt();
        }
        return performerChanged ? times.endsAt().orElseThrow() : KoreanTime.startOfDay(times.date());
    }
}
