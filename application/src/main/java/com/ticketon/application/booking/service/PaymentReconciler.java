package com.ticketon.application.booking.service;

import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.payment.PaymentLookupResult;
import com.ticketon.domain.policy.ProposedPolicy;
import java.time.Clock;
import org.springframework.stereotype.Component;

/**
 * 결과를 모르는 결제 하나를 결제 업체에 물어 맞춘다(docs/06 "응답이 안 오는 결제"). 확정과 실패는 화면에서 승인할 때와 같은 길({@link PaymentOutcomes})을
 * 지난다. 트랜잭션 밖에서 부른다.
 */
@Component
class PaymentReconciler {

    private final PaymentGatewayPort paymentGatewayPort;
    private final PaymentOutcomes paymentOutcomes;
    private final Clock clock;

    PaymentReconciler(PaymentGatewayPort paymentGatewayPort, PaymentOutcomes paymentOutcomes, Clock clock) {
        this.paymentGatewayPort = paymentGatewayPort;
        this.paymentOutcomes = paymentOutcomes;
        this.clock = clock;
    }

    /**
     * @param booking 확인 필요이거나, 실패로 끝났는데 결제 업체가 소식을 보낸 예매 건
     * @return 결과가 정해졌는지. 아직 모르면 false — 나중에 다시 부른다
     * @throws IllegalStateException 사람이 봐야 하는 결제면 — 승인된 금액이 다르거나, 일부만 취소돼 있거나, 돌려줘야 할 돈을 돌려주지 못했다
     */
    boolean reconcile(Booking booking) {
        return switch (paymentGatewayPort.findByOrderId(booking.number().value())) {
            case PaymentLookupResult.Found(GatewayPayment payment) when booking.status() == BookingPaymentStatus.FAILED ->
                    returnStrayPayment(booking, payment);
            case PaymentLookupResult.Found(GatewayPayment payment) -> settle(booking, payment);
            case PaymentLookupResult.NotFound _ -> failIfTooLate(booking);
            case PaymentLookupResult.Unknown _ -> false;
        };
    }

    private boolean settle(Booking booking, GatewayPayment payment) {
        return switch (payment.status()) {
            case APPROVED -> {
                if (!payment.isApprovedFor(booking.amount())) {
                    throw new IllegalStateException("승인된 금액이 예매 건과 다릅니다: 예매 건 " + booking.id().orElseThrow() + ", " + payment);
                }
                yield paymentOutcomes.approved(booking).booking().isSettled();
            }
            case CANCELLED -> paymentOutcomes.refunded(booking).booking().isSettled();
            case NOT_APPROVED -> fail(booking);
            case NOT_APPROVED_YET -> failIfTooLate(booking);
            case PARTIALLY_CANCELLED -> throw new IllegalStateException(
                    "확정하지 않은 결제가 일부만 취소돼 있습니다: 예매 건 " + booking.id().orElseThrow() + ", " + payment);
        };
    }

    /** 승인할 수 있는 시간이 남았으면 결제 업체가 아직 처리하고 있을 수 있다. */
    private boolean failIfTooLate(Booking booking) {
        return booking.hasWaitedForApproval(ProposedPolicy.PAYMENT_APPROVAL_WINDOW, clock.instant()) && fail(booking);
    }

    private boolean fail(Booking booking) {
        return booking.status() == BookingPaymentStatus.FAILED
                || paymentOutcomes.failed(booking, BookingPaymentFailure.NOT_APPROVED).booking().isSettled();
    }

    /** 실패로 끝낸 예매 건인데 돈이 빠져나갔다 — 티켓이 없으므로 받은 돈을 그대로 돌려준다. */
    private boolean returnStrayPayment(Booking booking, GatewayPayment payment) {
        if (!payment.isApprovedFor(booking.amount())) {
            return true;
        }
        PaymentGatewayResult answer = paymentGatewayPort.cancel(new PaymentCancelRequest(payment.paymentKey(), booking.amount(),
                "실패로 끝난 예매의 결제 환불", "failed-booking-" + booking.number().value()));
        if (answer instanceof PaymentGatewayResult.Success) {
            return true;
        }
        throw new IllegalStateException("실패로 끝난 예매 건이 승인돼 있는데 환불하지 못했습니다: 예매 건 " + booking.id().orElseThrow() + ", " + answer);
    }
}
