package com.ticketon.domain.booking;

import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.Ticket;
import java.util.List;
import java.util.Objects;

/**
 * 변경 한 번의 계산 — <b>기존 티켓 환불 + 새 티켓 전액 결제</b>다(docs/08 "계산뿐 아니라 처리도 취소 + 재예매입니다"). 차액만 움직이지 않고 돈이 두
 * 번 움직인다. {@link BookingChangeCalculator}가 만든다.
 * <pre>
 * S석 50,000원 → 2일 전 A석 30,000원   환불 35,000원, 결제 30,000원 → 5,000원이 관객에게
 * S석 50,000원 → 2일 전 VIP 80,000원   환불 35,000원, 결제 80,000원 → 45,000원 추가 결제
 * </pre>
 *
 * @param tickets 바꾸는 티켓마다 하나, 관객이 고른 순서대로
 */
public record BookingChange(List<ChangedTicket> tickets) {

    public BookingChange {
        tickets = List.copyOf(tickets);
        if (tickets.isEmpty()) {
            throw new IllegalArgumentException("바꾸는 티켓이 없습니다");
        }
    }

    /**
     * 티켓 한 장의 변경.
     *
     * @param replaced 바꿀 티켓
     * @param refund   그 티켓을 지금 취소할 때의 환불 — 기존 회차의 날짜로 계산했다. 배상은 옮기지 않는다
     * @param newPrice 새 티켓의 가격
     */
    public record ChangedTicket(Ticket replaced, TicketRefund refund, TicketPrice newPrice) {

        public ChangedTicket {
            Objects.requireNonNull(replaced, "replaced");
            Objects.requireNonNull(refund, "refund");
            Objects.requireNonNull(newPrice, "newPrice");
        }
    }

    /** 기존 티켓을 환불하는 금액. */
    public Money refundAmount() {
        return Money.sum(tickets.stream().map(ticket -> ticket.refund().refundAmount()).toList());
    }

    /** 새로 결제하는 금액 — 새 티켓의 가격 전부. */
    public Money paymentAmount() {
        return Money.sum(tickets.stream().map(ticket -> ticket.newPrice().price()).toList());
    }

    /** 환불이 더 크면 그 차이 — 결과로 관객에게 돌아가는 돈. 아니면 0원. */
    public Money returnedToAudience() {
        return refundAmount().minus(refundAmount().min(paymentAmount()));
    }

    /** 결제가 더 크면 그 차이 — 결과로 관객이 더 내는 돈. 아니면 0원. */
    public Money additionalPayment() {
        return paymentAmount().minus(refundAmount().min(paymentAmount()));
    }
}
