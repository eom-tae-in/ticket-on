package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.SendDueRefundsUseCase;
import com.ticketon.application.payment.port.out.PaymentRefundRepository;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.payment.PaymentRefund;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 끝나지 않은 환불을 하나씩 다시 보낸다({@link RefundSender}). */
@Service
public class SendDueRefundsService implements SendDueRefundsUseCase {

    private final PaymentRefundRepository paymentRefundRepository;
    private final RefundSender refundSender;
    private final Clock clock;

    SendDueRefundsService(PaymentRefundRepository paymentRefundRepository, RefundSender refundSender, Clock clock) {
        this.paymentRefundRepository = paymentRefundRepository;
        this.refundSender = refundSender;
        this.clock = clock;
    }

    @Override
    public int sendDue() {
        int completed = 0;
        List<String> rejections = new ArrayList<>();
        List<RuntimeException> failures = new ArrayList<>();
        for (PaymentRefund refund : paymentRefundRepository.findDue(clock.instant())) {
            try {
                switch (refundSender.send(refund)) {
                    case PaymentGatewayResult.Success _ -> completed++;
                    case PaymentGatewayResult.NoResponse _ -> {
                    }
                    case PaymentGatewayResult.Failure _ ->
                            rejections.add(refund.id().orElseThrow() + "(" + refund.lastRejection().orElseThrow() + ")");
                }
            } catch (RuntimeException failure) {
                rejections.add(refund.id().orElseThrow() + "(보내지 못함)");
                failures.add(failure);
            }
        }
        if (!rejections.isEmpty()) {
            IllegalStateException failure = new IllegalStateException("끝내지 못한 환불이 있습니다: " + rejections + " (끝난 환불 " + completed + "건)");
            failures.forEach(failure::addSuppressed);
            throw failure;
        }
        return completed;
    }
}
