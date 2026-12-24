package com.ticketon.domain.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.ticketon.domain.pricing.Money;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("결제 업체에 보낼 환불 — 돌려줄 때까지 다시 요청 (docs/99 E \"취소 · 환불\")")
class PaymentRefundTest {

    private static final Instant NOW = Instant.parse("2027-03-10T03:00:00Z");

    @Test
    @DisplayName("답이 없으면 같은 멱등 키로 1분 뒤 다시 묻는다")
    void noResponse() {
        PaymentRefund refund = saved();
        String key = refund.toCancelRequest("toss-key").idempotencyKey();

        refund.postpone(NOW);

        assertThat(refund.nextAttemptAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(refund.toCancelRequest("toss-key").idempotencyKey()).isEqualTo(key);
    }

    @Test
    @DisplayName("거절되면 새 멱등 키로 1분, 2분, 4분 뒤 다시 요청하고 간격은 한 시간을 넘지 않는다")
    void rejected() {
        PaymentRefund refund = saved();
        String key = refund.toCancelRequest("toss-key").idempotencyKey();

        for (long minutes : new long[] {1, 2, 4, 8, 16, 32, 60, 60}) {
            refund.reject("NOT_CANCELABLE_AMOUNT 잔액 부족", NOW);
            assertThat(refund.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(minutes)));
        }
        assertThat(refund.rejectionCount()).isEqualTo(8);
        assertThat(refund.lastRejection()).contains("NOT_CANCELABLE_AMOUNT 잔액 부족");
        assertThat(refund.toCancelRequest("toss-key").idempotencyKey()).isNotEqualTo(key);
    }

    @Test
    @DisplayName("끝난 환불은 더 바뀌지 않는다")
    void completed() {
        PaymentRefund refund = saved();

        refund.complete(NOW);

        assertThat(refund.completedAt()).contains(NOW);
        assertThatIllegalStateException().isThrownBy(() -> refund.complete(NOW));
        assertThatIllegalStateException().isThrownBy(() -> refund.postpone(NOW));
        assertThatIllegalStateException().isThrownBy(() -> refund.reject("까닭", NOW));
    }

    @Test
    @DisplayName("0원은 돌려주지 않는다")
    void nothingToReturn() {
        assertThatIllegalArgumentException().isThrownBy(() -> PaymentRefund.request(77, Money.ZERO, "관객 취소", NOW));
    }

    private static PaymentRefund saved() {
        return PaymentRefund.restore(5, 77, Money.of(80_000), "관객 취소", NOW, NOW.plusSeconds(60), 0, null, null);
    }
}
