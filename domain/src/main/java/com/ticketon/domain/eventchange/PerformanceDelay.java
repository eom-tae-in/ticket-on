package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.policy.TimePolicy;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.common.KoreanTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * 공연 지연(docs/08 "공연 지연") — 주최자 사정으로 30분 이상 늦게 시작한 회차에 <b>입장한</b> 예매 티켓마다 결제 금액의 10%(묶음권은 그날 몫의 10%)를
 * 돌려준다. 티켓은 그대로 유효하고 불가항력 선택은 없다.
 * <pre>
 * 19:30 예정 → 20:15 시작 : 45분 지연, 처리    19:30 예정 → 19:40 시작 : 처리하지 않음
 * </pre>
 *
 * @param actualStart 실제로 시작한 시각
 * @param delay       예정보다 늦은 시간
 */
public record PerformanceDelay(Instant actualStart, Duration delay) {

    public PerformanceDelay {
        Objects.requireNonNull(actualStart, "actualStart");
        Objects.requireNonNull(delay, "delay");
    }

    /** @throws RuleViolationException 시작 전이거나, 실제 시작이 예정 시작과 지금 사이가 아니거나, 30분보다 덜 늦었으면 */
    public static PerformanceDelay judge(SessionTimes times, Instant actualStart, Instant now) {
        if (now.isBefore(times.startsAt())) {
            throw new RuleViolationException(EventChangeErrorCode.SESSION_NOT_STARTED, "시작 " + times.startsAt());
        }
        boolean afterEnd = times.endsAt().filter(endsAt -> actualStart.isAfter(endsAt)).isPresent();
        if (actualStart.isBefore(times.startsAt()) || actualStart.isAfter(now) || afterEnd) {
            throw new RuleViolationException(EventChangeErrorCode.ACTUAL_START_OUT_OF_RANGE,
                    "예정 " + times.startsAt() + ", 실제 " + actualStart);
        }
        Duration delay = Duration.between(times.startsAt(), actualStart);
        if (delay.compareTo(TimePolicy.DELAY_REFUND_MINIMUM_DELAY) < 0) {
            throw new RuleViolationException(EventChangeErrorCode.DELAY_TOO_SHORT, "지연 " + delay);
        }
        return new PerformanceDelay(actualStart, delay);
    }

    /**
     * 행사가 끝난 뒤 30일까지 처리할 수 있다 — 대상을 정하는 입장 기록이 그때 지워진다.
     *
     * @param eventEndedAt 행사가 끝난 시각. 아직 끝나지 않았으면 null
     * @throws RuleViolationException 30일이 지났으면({@link EventChangeErrorCode#DELAY_HANDLING_CLOSED})
     */
    public static void requireOpen(Instant eventEndedAt, Instant now) {
        if (eventEndedAt != null && !now.isBefore(closesAt(eventEndedAt))) {
            throw new RuleViolationException(EventChangeErrorCode.DELAY_HANDLING_CLOSED, "행사 종료 " + eventEndedAt);
        }
    }

    static Instant closesAt(Instant eventEndedAt) {
        return KoreanTime.toInstant(KoreanTime.toDateTime(eventEndedAt).plus(TimePolicy.DELAY_HANDLING_DEADLINE_AFTER_EVENT_END));
    }

    /**
     * 예매 건 하나에서 그 회차에 입장한 티켓에 지연 환급을 남긴다. 티켓과 내역이 함께 바뀐다.
     *
     * @param enteredTickets 그 회차에 입장한, 유효한 예매 티켓들 — 하나 이상
     * @return 티켓마다 돌려줄 돈
     */
    public static List<BookingSettlement.TicketRefundShare> refund(List<Ticket> enteredTickets, long sessionId, PaymentHistory history,
            Instant now) {
        List<BookingSettlement.TicketRefundShare> shares = sharesOf(enteredTickets, sessionId);
        history.recordDelayRefund(enteredTickets, sessionId, now);
        shares.forEach(share -> share.ticket().recordPartialRefund(share.amount()));
        return shares;
    }

    /** 티켓마다 돌려줄 돈 — 처리하기 전에 보여 줄 때도 쓴다. */
    public static List<BookingSettlement.TicketRefundShare> sharesOf(List<Ticket> enteredTickets, long sessionId) {
        return enteredTickets.stream().map(ticket -> new BookingSettlement.TicketRefundShare(ticket, ticket.delayRefundShare(sessionId)))
                .toList();
    }
}
