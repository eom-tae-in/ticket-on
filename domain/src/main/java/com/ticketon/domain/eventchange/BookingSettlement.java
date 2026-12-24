package com.ticketon.domain.eventchange;

import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.policy.QuantityPolicy;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 예매 건 하나에서 회차 단위 취소({@link SessionCancellation})가 한 일 — 티켓을 취소하거나 그날만 빼고, 돌려줄 돈을 내역에 남긴 결과다(docs/08 "주최자
 * 귀책").
 * <pre>
 * 3일권 130,200원 (금 40,000 + 토 50,000 + 일 50,000, 7% 할인) — 토요일 취소
 *   환불 130,200 × 50,000 ÷ 140,000 = 46,500원 · 배상 4,650원 · 티켓은 그대로
 * </pre>
 * 배상은 처음 낸 그날 입장료의 10%다. 그 회차의 지연 환급을 먼저 받았어도 배상은 줄지 않는다.
 *
 * @param cancelledTickets 통째로 취소한 티켓
 * @param keptBundles      그날만 빠진 묶음권
 * @param refunds          티켓마다 돌려줄 돈. 0원인 티켓도 있다
 * @param compensations    배상 — 까닭마다 한 줄
 * @param held             배상을 보류했는지. 아니면 내역에 이미 남겼다
 */
public record BookingSettlement(List<Ticket> cancelledTickets, List<Ticket> keptBundles, List<TicketRefundShare> refunds,
        List<TicketCompensation> compensations, boolean held) {

    /** 티켓 한 장에 돌려줄 돈. */
    public record TicketRefundShare(Ticket ticket, Money amount) {
    }

    public BookingSettlement {
        cancelledTickets = List.copyOf(cancelledTickets);
        keptBundles = List.copyOf(keptBundles);
        refunds = List.copyOf(refunds);
        compensations = List.copyOf(compensations);
    }

    /**
     * 예매 건의 티켓을 정리한다. 티켓과 내역이 함께 바뀐다.
     *
     * @param tickets 그 예매 건의 티켓 전부 — 이번 취소가 닿지 않는 것은 그대로 둔다
     * @param history 그 예매 건의 내역
     */
    public static BookingSettlement settle(SessionCancellation cancellation, List<Ticket> tickets, PaymentHistory history, Instant now) {
        List<Ticket> affected = tickets.stream().filter(cancellation::affects).sorted(Comparator.comparingInt(Ticket::sequence)).toList();
        List<Ticket> whole = affected.stream().filter(cancellation::cancelsWhole).toList();
        List<Ticket> bundles = affected.stream().filter(ticket -> !whole.contains(ticket)).toList();
        Settling settling = new Settling(cancellation, history, now);
        settling.cancelWhole(whole);
        settling.refundDays(bundles);
        return new BookingSettlement(whole, bundles, settling.refunds, settling.compensations, cancellation.cause().holdsCompensation());
    }

    public boolean isEmpty() {
        return cancelledTickets.isEmpty() && keptBundles.isEmpty();
    }

    public Money refundTotal() {
        return Money.sum(refunds.stream().map(TicketRefundShare::amount).toList());
    }

    public Money compensationTotal() {
        return Money.sum(compensations.stream().map(TicketCompensation::amount).toList());
    }

    /** 예매 건 하나를 정리하는 동안 쌓는 것. */
    private static final class Settling {

        private final SessionCancellation cancellation;
        private final PaymentHistory history;
        private final Instant now;
        private final List<TicketRefundShare> refunds = new ArrayList<>();
        private final List<TicketCompensation> compensations = new ArrayList<>();

        private Settling(SessionCancellation cancellation, PaymentHistory history, Instant now) {
            this.cancellation = cancellation;
            this.history = history;
            this.now = now;
        }

        private void cancelWhole(List<Ticket> tickets) {
            if (tickets.isEmpty()) {
                return;
            }
            Money compensation = Money.sum(tickets.stream().map(this::compensationOf).toList());
            tickets.forEach(ticket -> {
                refunds.add(new TicketRefundShare(ticket, ticket.refundBaseAmount()));
                ticket.cancel(cancellation.reason(), now);
            });
            Money refund = Money.sum(tickets.stream().map(Ticket::refundBaseAmount).toList());
            if (refund.isZero()) {
                return;
            }
            history.recordCancellationRefund(tickets, refund, now);
            compensate(PaymentHistoryCause.cancellation(cancellation.reason()), tickets, compensation);
        }

        private void refundDays(List<Ticket> bundles) {
            Map<Long, List<Ticket>> bySession = new TreeMap<>();
            bundles.forEach(ticket -> cancellation.affectedSessionsOf(ticket)
                    .forEach(sessionId -> bySession.computeIfAbsent(sessionId, _ -> new ArrayList<>()).add(ticket)));
            bySession.forEach(this::refundDay);
        }

        private void refundDay(long sessionId, List<Ticket> bundles) {
            List<TicketRefundShare> shares = bundles.stream()
                    .map(ticket -> new TicketRefundShare(ticket, history.bundleDayRefundOf(ticket, sessionId))).toList();
            history.recordBundleDayRefund(bundles, sessionId, now);
            shares.forEach(share -> share.ticket().recordPartialRefund(share.amount()));
            refunds.addAll(shares);
            compensate(PaymentHistoryCause.bundleDayShare(sessionId), bundles,
                    Money.sum(bundles.stream().map(ticket -> tenPercentOf(ticket.dayShare(sessionId))).toList()));
        }

        /** 이번에 못 쓰게 된 회차의 몫의 10%. 회차가 모두 이번 대상이면 낸 돈 전부의 10%다. */
        private Money compensationOf(Ticket ticket) {
            List<Long> affected = cancellation.affectedSessionsOf(ticket);
            return tenPercentOf(affected.size() == ticket.sessions().size() ? ticket.paidAmount()
                    : Money.sum(affected.stream().map(ticket::dayShare).toList()));
        }

        private void compensate(PaymentHistoryCause refundCause, List<Ticket> tickets, Money amount) {
            if (amount.isZero()) {
                return;
            }
            compensations.add(new TicketCompensation(refundCause, tickets.stream().map(ticket -> ticket.id().orElseThrow()).toList(), amount));
            if (!cancellation.cause().holdsCompensation()) {
                history.recordCompensation(refundCause, tickets, amount, now);
            }
        }

        private static Money tenPercentOf(Money amount) {
            return amount.percentShare(QuantityPolicy.COMPENSATION_RATE);
        }
    }
}
