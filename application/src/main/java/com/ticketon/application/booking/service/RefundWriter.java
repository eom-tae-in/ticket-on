package com.ticketon.application.booking.service;

import com.ticketon.application.payment.port.out.PaymentRefundRepository;
import com.ticketon.domain.payment.PaymentRefund;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/** 돌려줄 돈을 그 돈을 받은 결제마다 하나로 모아 저장한다. 티켓을 취소하는 트랜잭션 안에서 부르고, 결제 업체에는 끝난 뒤에 요청한다({@link RefundSender}). */
@Component
public class RefundWriter {

    private final PaymentRefundRepository paymentRefundRepository;

    RefundWriter(PaymentRefundRepository paymentRefundRepository) {
        this.paymentRefundRepository = paymentRefundRepository;
    }

    /**
     * 티켓 한 장의 환불액.
     *
     * @param amount 0원이면 돌려줄 것이 없다
     */
    public record TicketRefundAmount(Ticket ticket, Money amount) {
    }

    /** @return 결제 업체에 요청할 환불 — 결제마다 하나. 돌려줄 돈이 없는 결제는 빠진다 */
    public List<PaymentRefund> add(TicketPayments payments, List<TicketRefundAmount> refunds, String reason, Instant now) {
        Map<Long, Money> amountByPayment = new TreeMap<>();
        refunds.forEach(refund -> amountByPayment.merge(payments.paymentOf(refund.ticket()).id().orElseThrow(), refund.amount(), Money::plus));
        return amountByPayment.entrySet().stream()
                .filter(payment -> !payment.getValue().isZero())
                .map(payment -> paymentRefundRepository.add(PaymentRefund.request(payment.getKey(), payment.getValue(), reason, now)))
                .toList();
    }
}
