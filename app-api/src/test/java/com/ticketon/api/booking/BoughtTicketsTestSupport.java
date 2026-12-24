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
import java.util.UUID;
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

    /** 박정훈이 소유권을 다른 사람에게 넘기고 운영자로 남는다. */
    protected void handOverOwnership() {
        jdbcTemplate.update("""
                UPDATE staff_membership SET role = 'OPERATOR'
                WHERE organizer_id = (SELECT organizer_id FROM event WHERE id = ?)""", eventId);
        String email = "owner-" + eventId + "@example.com";
        jdbcTemplate.update("""
                WITH owner AS (
                    INSERT INTO staff_account (status, name, nickname, email, email_lowercase, password_hash, signed_up_at,
                        email_verified_at)
                    VALUES ('ACTIVE', '김새벽', ?, ?, ?, ?, now(), now()) RETURNING id)
                INSERT INTO staff_membership (organizer_id, staff_account_id, role, started_at)
                SELECT event.organizer_id, owner.id, 'OWNER', now() FROM event, owner WHERE event.id = ?""",
                "새벽" + eventId, email, email, passwordHash(), eventId);
    }

    protected Browser admin() throws Exception {
        return adminOf("ADMIN");
    }

    protected Browser superAdmin() throws Exception {
        return adminOf("SUPER_ADMIN");
    }

    private Browser adminOf(String grade) throws Exception {
        String email = "admin-" + UUID.randomUUID().toString().substring(0, 8) + "@ticket-on.example";
        jdbcTemplate.update("INSERT INTO admin_account (grade, email, email_lowercase, password_hash, issued_at) VALUES (?, ?, ?, ?, now())",
                grade, email, email, passwordHash());
        Browser browser = new Browser();
        browser.send("POST", "/api/auth/admin/login", Map.of("email", email, "password", "saebyeok1234!"), 200);
        return browser;
    }
}
