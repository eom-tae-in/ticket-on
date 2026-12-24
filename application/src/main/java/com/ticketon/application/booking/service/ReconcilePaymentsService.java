package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.ReconcilePaymentsResult;
import com.ticketon.application.booking.port.in.ReconcilePaymentsUseCase;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.policy.ProposedPolicy;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** 결과를 모르는 결제 맞추기 — 하나씩 따로 맞춘다({@link PaymentReconciler}). 하나가 실패해도 나머지를 처리한 뒤 모아 던진다. */
@Service
public class ReconcilePaymentsService implements ReconcilePaymentsUseCase {

    private final BookingRepository bookingRepository;
    private final PaymentReconciler paymentReconciler;
    private final Clock clock;

    ReconcilePaymentsService(BookingRepository bookingRepository, PaymentReconciler paymentReconciler, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.paymentReconciler = paymentReconciler;
        this.clock = clock;
    }

    @Override
    public ReconcilePaymentsResult reconcileAll() {
        int settled = 0;
        int waiting = 0;
        Map<Long, RuntimeException> failures = new LinkedHashMap<>();
        for (Booking booking : bookingRepository.findUnconfirmedRequestedBy(
                clock.instant().minus(ProposedPolicy.PAYMENT_RECONCILIATION_DELAY))) {
            try {
                if (paymentReconciler.reconcile(booking)) {
                    settled++;
                } else {
                    waiting++;
                }
            } catch (RuntimeException failure) {
                failures.put(booking.id().orElseThrow(), failure);
            }
        }
        if (!failures.isEmpty()) {
            List<RuntimeException> causes = List.copyOf(failures.values());
            IllegalStateException failure = new IllegalStateException("맞추지 못한 결제가 있습니다: 예매 건 " + failures.keySet()
                    + " (맞춘 결제 " + settled + "건)", causes.getFirst());
            causes.stream().skip(1).forEach(failure::addSuppressed);
            throw failure;
        }
        return new ReconcilePaymentsResult(settled, waiting);
    }

    @Override
    public void reconcileOne(String bookingNumber) {
        if (!BookingNumber.isValid(bookingNumber)) {
            return;
        }
        bookingRepository.findByNumber(new BookingNumber(bookingNumber))
                .filter(booking -> booking.status() == BookingPaymentStatus.NEEDS_CONFIRMATION
                        || booking.status() == BookingPaymentStatus.FAILED && booking.approvalRequest().isPresent())
                .ifPresent(paymentReconciler::reconcile);
    }
}
