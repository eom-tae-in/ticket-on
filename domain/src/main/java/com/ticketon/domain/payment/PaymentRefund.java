package com.ticketon.domain.payment;

import com.ticketon.domain.policy.ProposedPolicy;
import com.ticketon.domain.pricing.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 결제 업체에 보낼 환불 하나. <b>티켓을 취소하는 트랜잭션에서 함께 저장하고, 결제 업체에는 그 뒤에 요청한다</b>(docs/99 E "취소 · 환불") — 취소한 표로
 * 돌려줄 돈이 우리 쪽에 반드시 남아, 결제 업체가 답하지 않거나 서버가 멈춰도 끝날 때까지 다시 요청한다.
 * <p>
 * <b>멱등 키</b>({@link #idempotencyKey})가 같으면 결제 업체는 한 번만 돌려준다. 답이 없으면 같은 키로 다시 묻는다 — 이미 돌려줬을 수 있다. 거절됐으면
 * 돌려준 것이 없으므로 새 키로 다시 요청한다. 같은 키로는 같은 거절이 돌아온다.
 */
public final class PaymentRefund {

    private static final long LONGEST_RETRY_DELAY_MINUTES = ProposedPolicy.LONGEST_REFUND_RETRY_DELAY.toMinutes();

    private final Long id;
    private final long bookingId;
    private final Money amount;
    private final String reason;
    private final Instant requestedAt;
    private Instant nextAttemptAt;
    private int rejectionCount;
    private String lastRejection;
    private Instant completedAt;

    private PaymentRefund(Long id, long bookingId, Money amount, String reason, Instant requestedAt, Instant nextAttemptAt,
            int rejectionCount, String lastRejection, Instant completedAt) {
        this.id = id;
        this.bookingId = bookingId;
        this.amount = Objects.requireNonNull(amount, "amount");
        this.reason = Objects.requireNonNull(reason, "reason");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt, "nextAttemptAt");
        this.rejectionCount = rejectionCount;
        this.lastRejection = lastRejection;
        this.completedAt = completedAt;
        if (amount.isZero()) {
            throw new IllegalArgumentException("돌려줄 금액은 1원 이상이어야 합니다");
        }
        if (rejectionCount < 0 || (rejectionCount > 0) != (lastRejection != null)) {
            throw new IllegalArgumentException("거절된 횟수와 까닭이 맞지 않습니다: " + rejectionCount + ", " + lastRejection);
        }
    }

    /**
     * 티켓을 취소하며 돌려줄 돈을 적는다. 바로 한 번 요청하므로, 되풀이하는 작업은 그 답을 기다릴 만큼 지난 뒤에 집는다.
     *
     * @param bookingId 돌려줄 결제의 예매 건
     * @param reason    결제 업체 기록에 남는 까닭
     */
    public static PaymentRefund request(long bookingId, Money amount, String reason, Instant now) {
        return new PaymentRefund(null, bookingId, amount, reason, now, now.plus(ProposedPolicy.PAYMENT_RECONCILIATION_DELAY), 0, null, null);
    }

    /** 저장소에서 읽은 값으로 되살린다. 아직 거절된 적이 없으면 lastRejection, 끝나지 않았으면 completedAt이 null이다. */
    public static PaymentRefund restore(long id, long bookingId, Money amount, String reason, Instant requestedAt, Instant nextAttemptAt,
            int rejectionCount, String lastRejection, Instant completedAt) {
        return new PaymentRefund(id, bookingId, amount, reason, requestedAt, nextAttemptAt, rejectionCount, lastRejection, completedAt);
    }

    /** 결제 업체에 넘길 요청. */
    public PaymentCancelRequest toCancelRequest(String paymentKey) {
        return new PaymentCancelRequest(paymentKey, amount, reason, idempotencyKey());
    }

    private String idempotencyKey() {
        return "refund-" + id().orElseThrow() + "-" + rejectionCount;
    }

    /** 결제 업체가 돌려줬다. */
    public void complete(Instant now) {
        requireOpen();
        completedAt = Objects.requireNonNull(now, "now");
    }

    /** 답이 없다 — 돌려줬는지 모르므로 같은 키로 곧 다시 묻는다. */
    public void postpone(Instant now) {
        requireOpen();
        nextAttemptAt = now.plus(ProposedPolicy.PAYMENT_RECONCILIATION_DELAY);
    }

    /** 결제 업체가 거절했다. 거절이 이어지면 간격을 두 배씩 늘린다 — 포기하지는 않는다. */
    public void reject(String rejection, Instant now) {
        requireOpen();
        lastRejection = Objects.requireNonNull(rejection, "rejection");
        long doubled = 1L << Math.min(rejectionCount, Integer.SIZE - 2);
        rejectionCount++;
        nextAttemptAt = now.plus(Duration.ofMinutes(Math.min(doubled, LONGEST_RETRY_DELAY_MINUTES)));
    }

    private void requireOpen() {
        if (completedAt != null) {
            throw new IllegalStateException("이미 끝난 환불입니다: " + id);
        }
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long bookingId() {
        return bookingId;
    }

    public Money amount() {
        return amount;
    }

    public String reason() {
        return reason;
    }

    public Instant requestedAt() {
        return requestedAt;
    }

    /** 되풀이하는 작업이 이 시각부터 다시 요청한다. */
    public Instant nextAttemptAt() {
        return nextAttemptAt;
    }

    public int rejectionCount() {
        return rejectionCount;
    }

    public Optional<String> lastRejection() {
        return Optional.ofNullable(lastRejection);
    }

    /** 돌려준 것을 확인한 시각. 아직이면 비어 있다. */
    public Optional<Instant> completedAt() {
        return Optional.ofNullable(completedAt);
    }
}
