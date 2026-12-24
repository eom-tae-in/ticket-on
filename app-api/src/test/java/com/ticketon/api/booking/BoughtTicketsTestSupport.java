package com.ticketon.api.booking;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willAnswer;

import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentApprovalRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.util.Map;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;

/** 표를 사 둔 관객이 필요한 시험의 공통 준비 — 결제 업체만 가짜다. */
public abstract class BoughtTicketsTestSupport extends SeatHoldTestSupport {

    protected static final String APPROVAL = "/api/audience/bookings/payment-approval";

    @MockitoBean
    protected PaymentGatewayPort paymentGatewayPort;

    /** 선점한 자리를 사고 예매 건 id를 돌려준다. */
    protected long buy(Browser audience, long holdId) throws Exception {
        gatewayApproves();
        return approve(audience, requestPayment(audience, holdId, null, 201), 200).get("bookingId").asLong();
    }

    /** 요청한 금액 그대로 승인한다. */
    protected void gatewayApproves() {
        willAnswer(call -> {
            PaymentApprovalRequest request = call.getArgument(0);
            Money amount = request.amount();
            return new PaymentGatewayResult.Success(
                    new GatewayPayment(request.paymentKey(), request.orderId(), GatewayPaymentStatus.APPROVED, amount, amount));
        }).given(paymentGatewayPort).approve(any());
    }

    protected static Map<String, Object> approval(JsonNode payment) {
        String bookingNumber = payment.get("bookingNumber").asString();
        return Map.of("paymentKey", "toss-" + bookingNumber, "bookingNumber", bookingNumber, "amount", payment.get("amount").asLong());
    }

    protected static JsonNode approve(Browser audience, JsonNode payment, int expectedStatus) throws Exception {
        return audience.send("POST", APPROVAL, approval(payment), expectedStatus);
    }
}
