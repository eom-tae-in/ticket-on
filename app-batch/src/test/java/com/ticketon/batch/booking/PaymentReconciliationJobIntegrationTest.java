package com.ticketon.batch.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.GatewayPaymentStatus;
import com.ticketon.domain.payment.PaymentLookupResult;
import com.ticketon.domain.pricing.Money;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 결제 업체만 가짜로 두고 결제 맞추기 작업을 직접 돌린다(#75 완료 조건). Docker가 없는 환경에서는 건너뛴다. */
@DisplayName("결과를 모르는 결제 맞추기 작업 (진짜 PostgreSQL)")
class PaymentReconciliationJobIntegrationTest extends BookingJobTestSupport {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @MockitoBean
    private PaymentGatewayPort paymentGatewayPort;

    @Autowired
    private PaymentReconciliationJob job;

    @Test
    @DisplayName("승인을 요청하고 1분이 지나면 물어보고, 승인됐으면 7분이 지났어도 티켓을 발급하고 자리를 판다")
    void approvedLater() {
        long hold = hold("PAYMENT");
        long seat = heldSeat(hold, 1, false);
        long booking = unconfirmedBooking(hold, seat);
        lookupAnswers(GatewayPaymentStatus.APPROVED, 50_000);

        runAt(STARTED_AT.plusSeconds(59));
        verify(paymentGatewayPort, never()).findByOrderId(any());

        runAt(STARTED_AT.plusMinutes(20));

        assertThat(bookingStatus(booking)).isEqualTo("PAID");
        assertThat(seatStatus(seat)).isEqualTo("SOLD");
        assertThat(holdStatus(hold)).isEqualTo("COMPLETED");
        assertThat(count("SELECT count(*) FROM ticket WHERE parent_kind = 'BOOKING' AND parent_id = ?", booking)).isEqualTo(1);
    }

    @Test
    @DisplayName("조회하지 못하면 계속 기다리고, 업체에 없는 결제면 10분 뒤 실패로 끝내고 시간이 지난 자리를 푼다")
    void notFound() {
        long hold = hold("PAYMENT");
        long seat = heldSeat(hold, 1, false);
        long booking = unconfirmedBooking(hold, seat);
        given(paymentGatewayPort.findByOrderId(any())).willReturn(new PaymentLookupResult.Unknown("시간 초과"));
        runAt(STARTED_AT.plusHours(1));
        assertThat(bookingStatus(booking)).isEqualTo("NEEDS_CONFIRMATION");

        given(paymentGatewayPort.findByOrderId(any())).willReturn(new PaymentLookupResult.NotFound());
        runAt(STARTED_AT.plusMinutes(10).minusSeconds(1));
        assertThat(bookingStatus(booking)).isEqualTo("NEEDS_CONFIRMATION");
        assertThat(seatStatus(seat)).isEqualTo("HELD");

        runAt(STARTED_AT.plusMinutes(10));
        assertThat(bookingStatus(booking)).isEqualTo("FAILED");
        assertThat(seatStatus(seat)).isEqualTo("AVAILABLE");
        assertThat(holdStatus(hold)).isEqualTo("EXPIRED");
    }

    @Test
    @DisplayName("승인된 금액이 예매 건과 다르면 확정하지 않고 사람이 보도록 알린다")
    void amountDiffers() {
        long hold = hold("PAYMENT");
        long booking = unconfirmedBooking(hold, heldSeat(hold, 1, false));
        lookupAnswers(GatewayPaymentStatus.APPROVED, 100);

        assertThatIllegalStateException().isThrownBy(() -> runAt(STARTED_AT.plusMinutes(1))).withMessageContaining("[" + booking + "]");

        assertThat(bookingStatus(booking)).isEqualTo("NEEDS_CONFIRMATION");
    }

    /** 20:00에 승인을 요청한 5만 원짜리 예매 건. */
    private long unconfirmedBooking(long hold, long seat) {
        long booking = booking(hold, seat, "NEEDS_CONFIRMATION");
        jdbcTemplate.update("UPDATE booking SET approval_requested_at = ? WHERE id = ?",
                STARTED_AT.atZone(KoreanTime.ZONE).toOffsetDateTime(), booking);
        return booking;
    }

    private void lookupAnswers(GatewayPaymentStatus status, long amount) {
        given(paymentGatewayPort.findByOrderId(any())).willAnswer(call -> new PaymentLookupResult.Found(
                new GatewayPayment("toss-key", call.getArgument(0), status, Money.of(amount), Money.of(amount))));
    }

    private String bookingStatus(long bookingId) {
        return jdbcTemplate.queryForObject("SELECT status FROM booking WHERE id = ?", String.class, bookingId);
    }

    private void runAt(LocalDateTime koreanTime) {
        MUTABLE_CLOCK.moveTo(koreanTime);
        job.run();
    }
}
