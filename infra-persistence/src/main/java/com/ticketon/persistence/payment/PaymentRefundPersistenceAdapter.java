package com.ticketon.persistence.payment;

import static com.ticketon.persistence.jooq.Tables.PAYMENT_REFUND;

import com.ticketon.application.payment.port.out.PaymentRefundRepository;
import com.ticketon.domain.payment.PaymentRefund;
import com.ticketon.domain.pricing.Money;
import com.ticketon.persistence.jooq.tables.records.PaymentRefundRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 결제 업체에 보낼 환불 저장소(payment_refund — V44) 어댑터. */
@Component
public class PaymentRefundPersistenceAdapter implements PaymentRefundRepository {

    private final DSLContext dsl;

    public PaymentRefundPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public PaymentRefund add(PaymentRefund refund) {
        if (refund.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 환불입니다: " + refund.id().getAsLong());
        }
        return dsl.insertInto(PAYMENT_REFUND)
                .set(PAYMENT_REFUND.BOOKING_ID, refund.bookingId())
                .set(PAYMENT_REFUND.AMOUNT, refund.amount().won())
                .set(PAYMENT_REFUND.REASON, refund.reason())
                .set(PAYMENT_REFUND.REQUESTED_AT, toDatabaseTime(refund.requestedAt()))
                .set(PAYMENT_REFUND.NEXT_ATTEMPT_AT, toDatabaseTime(refund.nextAttemptAt()))
                .set(PAYMENT_REFUND.REJECTION_COUNT, refund.rejectionCount())
                .returning()
                .fetchSingle(PaymentRefundPersistenceAdapter::toRefund);
    }

    @Override
    public void update(PaymentRefund refund) {
        dsl.update(PAYMENT_REFUND)
                .set(PAYMENT_REFUND.NEXT_ATTEMPT_AT, toDatabaseTime(refund.nextAttemptAt()))
                .set(PAYMENT_REFUND.REJECTION_COUNT, refund.rejectionCount())
                .set(PAYMENT_REFUND.LAST_REJECTION, refund.lastRejection().orElse(null))
                .set(PAYMENT_REFUND.COMPLETED_AT, refund.completedAt().map(PaymentRefundPersistenceAdapter::toDatabaseTime).orElse(null))
                .where(PAYMENT_REFUND.ID.eq(refund.id().orElseThrow()))
                .and(PAYMENT_REFUND.COMPLETED_AT.isNull())
                .execute();
    }

    @Override
    public List<PaymentRefund> findDue(Instant now) {
        return dsl.selectFrom(PAYMENT_REFUND)
                .where(PAYMENT_REFUND.COMPLETED_AT.isNull())
                .and(PAYMENT_REFUND.NEXT_ATTEMPT_AT.le(toDatabaseTime(now)))
                .orderBy(PAYMENT_REFUND.ID)
                .fetch(PaymentRefundPersistenceAdapter::toRefund);
    }

    private static PaymentRefund toRefund(PaymentRefundRecord row) {
        return PaymentRefund.restore(row.getId(), row.getBookingId(), Money.of(row.getAmount()), row.getReason(),
                row.getRequestedAt().toInstant(), row.getNextAttemptAt().toInstant(), row.getRejectionCount(), row.getLastRejection(),
                row.getCompletedAt() == null ? null : row.getCompletedAt().toInstant());
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
