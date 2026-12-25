package com.ticketon.persistence.payment;

import static com.ticketon.persistence.jooq.Tables.PAYMENT_HISTORY_ENTRY;
import static com.ticketon.persistence.jooq.Tables.PAYMENT_HISTORY_ENTRY_TICKET;

import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.payment.PaymentHistoryCause.BookingPayment;
import com.ticketon.domain.payment.PaymentHistoryCause.BundleDayShare;
import com.ticketon.domain.payment.PaymentHistoryCause.Cancellation;
import com.ticketon.domain.payment.PaymentHistoryCause.ChangePayment;
import com.ticketon.domain.payment.PaymentHistoryCause.PerformanceDelay;
import com.ticketon.domain.payment.PaymentHistoryEntry;
import com.ticketon.domain.payment.PaymentHistoryEntryKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.persistence.jooq.tables.records.PaymentHistoryEntryRecord;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 결제 · 환불 내역 저장소(payment_history_entry · payment_history_entry_ticket — V37) 어댑터. */
@Component
public class PaymentHistoryPersistenceAdapter implements PaymentHistoryRepository {

    private static final String BOOKING_PAYMENT = "BOOKING_PAYMENT";
    private static final String CHANGE_PAYMENT = "CHANGE_PAYMENT";
    private static final String CANCELLATION = "CANCELLATION";
    private static final String BUNDLE_DAY_SHARE = "BUNDLE_DAY_SHARE";
    private static final String PERFORMANCE_DELAY = "PERFORMANCE_DELAY";

    private final DSLContext dsl;

    public PaymentHistoryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void appendNew(PaymentHistory history) {
        history.entries().stream().filter(entry -> entry.id().isEmpty()).forEach(entry -> append(history.bookingId(), entry));
    }

    private void append(long bookingId, PaymentHistoryEntry entry) {
        CauseColumns cause = CauseColumns.of(entry.cause());
        long entryId = dsl.insertInto(PAYMENT_HISTORY_ENTRY)
                .set(PAYMENT_HISTORY_ENTRY.BOOKING_ID, bookingId)
                .set(PAYMENT_HISTORY_ENTRY.KIND, entry.kind().name())
                .set(PAYMENT_HISTORY_ENTRY.CAUSE, cause.name())
                .set(PAYMENT_HISTORY_ENTRY.CANCELLATION_REASON, cause.cancellationReason())
                .set(PAYMENT_HISTORY_ENTRY.SESSION_ID, cause.sessionId())
                .set(PAYMENT_HISTORY_ENTRY.AMOUNT, entry.amount().won())
                .set(PAYMENT_HISTORY_ENTRY.OCCURRED_AT, entry.occurredAt().atOffset(ZoneOffset.UTC))
                .returningResult(PAYMENT_HISTORY_ENTRY.ID)
                .fetchSingle()
                .value1();
        for (int index = 0; index < entry.ticketIds().size(); index++) {
            dsl.insertInto(PAYMENT_HISTORY_ENTRY_TICKET)
                    .set(PAYMENT_HISTORY_ENTRY_TICKET.ENTRY_ID, entryId)
                    .set(PAYMENT_HISTORY_ENTRY_TICKET.POSITION, index + 1)
                    .set(PAYMENT_HISTORY_ENTRY_TICKET.TICKET_ID, entry.ticketIds().get(index))
                    .execute();
        }
    }

    @Override
    public Optional<PaymentHistory> findByBooking(long bookingId) {
        return Optional.ofNullable(findByBookings(List.of(bookingId)).get(bookingId));
    }

    @Override
    public Map<Long, PaymentHistory> findByBookings(Collection<Long> bookingIds) {
        Map<Long, List<Long>> ticketIds = dsl.select(PAYMENT_HISTORY_ENTRY_TICKET.ENTRY_ID, PAYMENT_HISTORY_ENTRY_TICKET.TICKET_ID)
                .from(PAYMENT_HISTORY_ENTRY_TICKET)
                .join(PAYMENT_HISTORY_ENTRY).on(PAYMENT_HISTORY_ENTRY.ID.eq(PAYMENT_HISTORY_ENTRY_TICKET.ENTRY_ID))
                .where(PAYMENT_HISTORY_ENTRY.BOOKING_ID.in(bookingIds))
                .orderBy(PAYMENT_HISTORY_ENTRY_TICKET.ENTRY_ID, PAYMENT_HISTORY_ENTRY_TICKET.POSITION)
                .fetchGroups(PAYMENT_HISTORY_ENTRY_TICKET.ENTRY_ID, PAYMENT_HISTORY_ENTRY_TICKET.TICKET_ID);
        Map<Long, PaymentHistory> histories = new HashMap<>();
        dsl.selectFrom(PAYMENT_HISTORY_ENTRY)
                .where(PAYMENT_HISTORY_ENTRY.BOOKING_ID.in(bookingIds))
                .orderBy(PAYMENT_HISTORY_ENTRY.ID)
                .fetchGroups(PAYMENT_HISTORY_ENTRY.BOOKING_ID, row -> toEntry(row, ticketIds.get(row.getId())))
                .forEach((bookingId, entries) -> histories.put(bookingId, PaymentHistory.restore(bookingId, entries)));
        return histories;
    }

    private static PaymentHistoryEntry toEntry(PaymentHistoryEntryRecord row, List<Long> ticketIds) {
        return PaymentHistoryEntry.restore(row.getId(), PaymentHistoryEntryKind.valueOf(row.getKind()),
                new CauseColumns(row.getCause(), row.getCancellationReason(), row.getSessionId()).toCause(), Money.of(row.getAmount()),
                row.getOccurredAt().toInstant(), ticketIds);
    }

    /** 까닭을 담는 세 칸. 없는 칸은 null이다. */
    private record CauseColumns(String name, String cancellationReason, Long sessionId) {

        static CauseColumns of(PaymentHistoryCause cause) {
            return switch (cause) {
                case BookingPayment _ -> new CauseColumns(BOOKING_PAYMENT, null, null);
                case ChangePayment _ -> new CauseColumns(CHANGE_PAYMENT, null, null);
                case Cancellation cancellation -> new CauseColumns(CANCELLATION, cancellation.reason().name(), null);
                case BundleDayShare share -> new CauseColumns(BUNDLE_DAY_SHARE, null, share.sessionId());
                case PerformanceDelay delay -> new CauseColumns(PERFORMANCE_DELAY, null, delay.sessionId());
            };
        }

        PaymentHistoryCause toCause() {
            return switch (name) {
                case BOOKING_PAYMENT -> PaymentHistoryCause.bookingPayment();
                case CHANGE_PAYMENT -> PaymentHistoryCause.changePayment();
                case CANCELLATION -> PaymentHistoryCause.cancellation(TicketCancellationReason.valueOf(cancellationReason));
                case BUNDLE_DAY_SHARE -> PaymentHistoryCause.bundleDayShare(sessionId);
                case PERFORMANCE_DELAY -> PaymentHistoryCause.performanceDelay(sessionId);
                default -> throw new IllegalStateException("모르는 내역의 까닭입니다: " + name);
            };
        }
    }
}
