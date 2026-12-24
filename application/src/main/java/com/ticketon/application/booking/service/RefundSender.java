package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.application.payment.port.out.PaymentRefundRepository;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.payment.PaymentRefund;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** 저장해 둔 환불을 결제 업체에 요청하고 답을 적는다. 트랜잭션 밖에서 부른다. 두 곳에서 함께 보내도 멱등 키가 같아 한 번만 돌려준다. */
@Component
public class RefundSender {

    private final PaymentGatewayPort paymentGatewayPort;
    private final PaymentRefundRepository paymentRefundRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    RefundSender(PaymentGatewayPort paymentGatewayPort, PaymentRefundRepository paymentRefundRepository, BookingRepository bookingRepository,
            Clock clock) {
        this.paymentGatewayPort = paymentGatewayPort;
        this.paymentRefundRepository = paymentRefundRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    /** @return 결제 업체의 답. 끝나지 않았으면 나중에 다시 보낸다 */
    public PaymentGatewayResult send(PaymentRefund refund) {
        String paymentKey = bookingRepository.findById(refund.bookingId()).orElseThrow().approvalRequest().orElseThrow().paymentKey();
        PaymentGatewayResult answer = paymentGatewayPort.cancel(refund.toCancelRequest(paymentKey));
        switch (answer) {
            case PaymentGatewayResult.Success _ -> refund.complete(clock.instant());
            case PaymentGatewayResult.NoResponse _ -> refund.postpone(clock.instant());
            case PaymentGatewayResult.Failure(String code, String message) -> refund.reject(code + " " + message, clock.instant());
        }
        paymentRefundRepository.update(refund);
        return answer;
    }
}
