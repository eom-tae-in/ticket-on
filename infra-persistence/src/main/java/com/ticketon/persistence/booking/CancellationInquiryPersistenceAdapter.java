package com.ticketon.persistence.booking;

import static com.ticketon.persistence.jooq.Tables.CANCELLATION_INQUIRY;

import com.ticketon.application.booking.port.out.CancellationInquiryRepository;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.CancellationInquiry;
import com.ticketon.domain.booking.CancellationInquiryStatus;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.persistence.jooq.tables.records.CancellationInquiryRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/** 대신 취소 문의({@code cancellation_inquiry}). */
@Repository
class CancellationInquiryPersistenceAdapter implements CancellationInquiryRepository {

    private final DSLContext dsl;

    CancellationInquiryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    /** 기다리는 문의가 이미 있으면 유일 색인에 막혀 한 줄도 들어가지 않는다. */
    @Override
    public CancellationInquiry add(CancellationInquiry newInquiry) {
        return dsl.insertInto(CANCELLATION_INQUIRY)
                .set(CANCELLATION_INQUIRY.BOOKING_ID, newInquiry.bookingId())
                .set(CANCELLATION_INQUIRY.INQUIRED_AT, toDatabaseTime(newInquiry.inquiredAt()))
                .set(CANCELLATION_INQUIRY.ERROR_DESCRIPTION, newInquiry.errorDescription())
                .set(CANCELLATION_INQUIRY.REGISTERED_AT, toDatabaseTime(newInquiry.registeredAt()))
                .set(CANCELLATION_INQUIRY.STATUS, newInquiry.status().name())
                .onConflictDoNothing()
                .returning()
                .fetchOptional(CancellationInquiryPersistenceAdapter::toDomain)
                .orElseThrow(() -> new ConflictException(BookingErrorCode.CANCELLATION_INQUIRY_ALREADY_WAITING,
                        "예매 건 " + newInquiry.bookingId()));
    }

    @Override
    public Optional<CancellationInquiry> findById(long id) {
        return dsl.selectFrom(CANCELLATION_INQUIRY).where(CANCELLATION_INQUIRY.ID.eq(id))
                .fetchOptional(CancellationInquiryPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<CancellationInquiry> findByIdForUpdate(long id) {
        return dsl.selectFrom(CANCELLATION_INQUIRY).where(CANCELLATION_INQUIRY.ID.eq(id)).forUpdate()
                .fetchOptional(CancellationInquiryPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<CancellationInquiry> findWaitingByBooking(long bookingId) {
        return dsl.selectFrom(CANCELLATION_INQUIRY)
                .where(CANCELLATION_INQUIRY.BOOKING_ID.eq(bookingId))
                .and(CANCELLATION_INQUIRY.STATUS.eq(CancellationInquiryStatus.WAITING.name()))
                .fetchOptional(CancellationInquiryPersistenceAdapter::toDomain);
    }

    @Override
    public void update(CancellationInquiry closedInquiry) {
        dsl.update(CANCELLATION_INQUIRY)
                .set(CANCELLATION_INQUIRY.STATUS, closedInquiry.status().name())
                .set(CANCELLATION_INQUIRY.CLOSED_AT, closedInquiry.closedAt().map(CancellationInquiryPersistenceAdapter::toDatabaseTime).orElse(null))
                .set(CANCELLATION_INQUIRY.REJECTION_REASON, closedInquiry.rejectionReason().orElse(null))
                .where(CANCELLATION_INQUIRY.ID.eq(closedInquiry.id().orElseThrow()))
                .execute();
    }

    private static CancellationInquiry toDomain(CancellationInquiryRecord row) {
        return CancellationInquiry.restore(row.getId(), row.getBookingId(), row.getInquiredAt().toInstant(), row.getErrorDescription(),
                row.getRegisteredAt().toInstant(), CancellationInquiryStatus.valueOf(row.getStatus()),
                row.getClosedAt() == null ? null : row.getClosedAt().toInstant(), row.getRejectionReason());
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
