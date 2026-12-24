package com.ticketon.batch.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 결제 업체만 가짜로 두고 환불 다시 요청 작업을 직접 돌린다(#79 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("끝나지 않은 환불 다시 요청 작업 (진짜 PostgreSQL)")
class RefundRetryJobIntegrationTest extends BookingJobTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoBean
    private PaymentGatewayPort paymentGatewayPort;

    @Autowired
    private RefundRetryJob job;

    @Test
    @DisplayName("답이 없으면 같은 멱등 키로, 거절되면 새 키로 다시 보내고, 돌려받으면 그만둔다")
    void untilReturned() {
        long refund = refund();
        given(paymentGatewayPort.cancel(any())).willReturn(new PaymentGatewayResult.NoResponse("시간 초과"),
                new PaymentGatewayResult.Failure("PROVIDER_ERROR", "잠시 후 다시 시도해 주세요."),
                new PaymentGatewayResult.Success(new GatewayPayment("toss-key", "482915060091", GatewayPaymentStatus.CANCELLED,
                        Money.of(50_000), Money.ZERO)));

        runAt(STARTED_AT.plusSeconds(59));
        runAt(STARTED_AT.plusMinutes(1));
        assertThatIllegalStateException().isThrownBy(() -> runAt(STARTED_AT.plusMinutes(2))).withMessageContaining(refund + "(PROVIDER_ERROR");
        assertThat(completed(refund)).isFalse();
        runAt(STARTED_AT.plusMinutes(3));
        assertThat(completed(refund)).isTrue();
        runAt(STARTED_AT.plusHours(3));

        ArgumentCaptor<PaymentCancelRequest> requests = ArgumentCaptor.forClass(PaymentCancelRequest.class);
        verify(paymentGatewayPort, times(3)).cancel(requests.capture());
        String key = "refund-" + refund + "-";
        assertThat(requests.getAllValues()).extracting(PaymentCancelRequest::idempotencyKey).containsExactly(key + 0, key + 0, key + 1);
        assertThat(requests.getAllValues()).extracting(PaymentCancelRequest::amount).containsOnly(Money.of(50_000));
    }

    /** 20:00에 취소해 5만 원을 돌려줘야 하는 예매 건. */
    private long refund() {
        long hold = hold("PAYMENT");
        long booking = booking(hold, heldSeat(hold, 1, false), "NEEDS_CONFIRMATION");
        OffsetDateTime requestedAt = STARTED_AT.atZone(KoreanTime.ZONE).toOffsetDateTime();
        return insert("INSERT INTO payment_refund (booking_id, amount, reason, requested_at, next_attempt_at, rejection_count) "
                + "VALUES (?, 50000, '관객 취소', ?, ?, 0) RETURNING id", booking, requestedAt, requestedAt.plusMinutes(1));
    }

    private boolean completed(long refundId) {
        return count("SELECT count(*) FROM payment_refund WHERE id = ? AND completed_at IS NOT NULL", refundId) == 1;
    }

    private void runAt(LocalDateTime koreanTime) {
        MUTABLE_CLOCK.moveTo(koreanTime);
        job.run();
    }
}
