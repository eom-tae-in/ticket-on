package com.ticketon.persistence.ticket;

import static com.ticketon.persistence.jooq.Tables.QR_REISSUE_REQUEST;
import static com.ticketon.persistence.jooq.Tables.QR_REISSUE_REQUEST_TICKET;

import com.ticketon.application.ticket.port.out.QrReissueRequestRepository;
import com.ticketon.domain.organizer.RejectionReason;
import com.ticketon.domain.ticket.QrReissueReason;
import com.ticketon.domain.ticket.QrReissueReasonKind;
import com.ticketon.domain.ticket.QrReissueRequest;
import com.ticketon.domain.ticket.QrReissueStatus;
import com.ticketon.persistence.jooq.tables.records.QrReissueRequestRecord;
import com.ticketon.persistence.jooq.tables.records.QrReissueRequestTicketRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** QR 재발행 신청 저장소(qr_reissue_request · qr_reissue_request_ticket — V46) 어댑터. */
@Component
public class QrReissueRequestPersistenceAdapter implements QrReissueRequestRepository {

    private final DSLContext dsl;

    public QrReissueRequestPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public QrReissueRequest add(QrReissueRequest newRequest) {
        if (newRequest.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 QR 재발행 신청입니다: " + newRequest.id().getAsLong());
        }
        long requestId = dsl.insertInto(QR_REISSUE_REQUEST)
                .set(QR_REISSUE_REQUEST.EVENT_ID, newRequest.eventId())
                .set(QR_REISSUE_REQUEST.BOOKING_ID, newRequest.bookingId())
                .set(QR_REISSUE_REQUEST.AUDIENCE_ACCOUNT_ID, newRequest.audienceAccountId())
                .set(QR_REISSUE_REQUEST.REASON_KIND, newRequest.reason().kind().name())
                .set(QR_REISSUE_REQUEST.REASON_TEXT, newRequest.reason().text())
                .set(QR_REISSUE_REQUEST.REQUESTED_AT, toDatabaseTime(newRequest.requestedAt()))
                .set(QR_REISSUE_REQUEST.STATUS, newRequest.status().name())
                .returningResult(QR_REISSUE_REQUEST.ID)
                .fetchSingle()
                .value1();
        for (long ticketId : newRequest.ticketIds()) {
            dsl.insertInto(QR_REISSUE_REQUEST_TICKET)
                    .set(QR_REISSUE_REQUEST_TICKET.REQUEST_ID, requestId)
                    .set(QR_REISSUE_REQUEST_TICKET.TICKET_ID, ticketId)
                    .set(QR_REISSUE_REQUEST_TICKET.EVENT_ID, newRequest.eventId())
                    .set(QR_REISSUE_REQUEST_TICKET.REISSUED, false)
                    .execute();
        }
        return findById(requestId).orElseThrow();
    }

    @Override
    public Optional<QrReissueRequest> findById(long requestId) {
        return dsl.selectFrom(QR_REISSUE_REQUEST).where(QR_REISSUE_REQUEST.ID.eq(requestId)).fetchOptional().map(this::toRequest);
    }

    @Override
    public Optional<QrReissueRequest> findByIdForUpdate(long requestId) {
        return dsl.selectFrom(QR_REISSUE_REQUEST).where(QR_REISSUE_REQUEST.ID.eq(requestId)).forUpdate().fetchOptional().map(this::toRequest);
    }

    @Override
    public void update(QrReissueRequest reviewed) {
        long requestId = reviewed.id().orElseThrow();
        int updated = dsl.update(QR_REISSUE_REQUEST)
                .set(QR_REISSUE_REQUEST.STATUS, reviewed.status().name())
                .set(QR_REISSUE_REQUEST.REVIEWED_AT, reviewed.reviewedAt().map(QrReissueRequestPersistenceAdapter::toDatabaseTime).orElse(null))
                .set(QR_REISSUE_REQUEST.REJECTION_REASON, reviewed.rejectionReason().map(RejectionReason::text).orElse(null))
                .where(QR_REISSUE_REQUEST.ID.eq(requestId))
                .execute();
        if (updated == 0) {
            throw new IllegalArgumentException("표에 없는 QR 재발행 신청입니다: " + requestId);
        }
        dsl.update(QR_REISSUE_REQUEST_TICKET)
                .set(QR_REISSUE_REQUEST_TICKET.REISSUED, true)
                .where(QR_REISSUE_REQUEST_TICKET.REQUEST_ID.eq(requestId))
                .and(QR_REISSUE_REQUEST_TICKET.TICKET_ID.in(reviewed.reissuedTicketIds()))
                .execute();
    }

    @Override
    public Set<Long> findRequestedTicketIds(long bookingId) {
        return new HashSet<>(dsl.select(QR_REISSUE_REQUEST_TICKET.TICKET_ID)
                .from(QR_REISSUE_REQUEST_TICKET)
                .join(QR_REISSUE_REQUEST).on(QR_REISSUE_REQUEST.ID.eq(QR_REISSUE_REQUEST_TICKET.REQUEST_ID))
                .where(QR_REISSUE_REQUEST.BOOKING_ID.eq(bookingId))
                .and(QR_REISSUE_REQUEST.STATUS.eq(QrReissueStatus.REQUESTED.name()))
                .fetch(QR_REISSUE_REQUEST_TICKET.TICKET_ID));
    }

    private QrReissueRequest toRequest(QrReissueRequestRecord request) {
        List<QrReissueRequestTicketRecord> tickets = dsl.selectFrom(QR_REISSUE_REQUEST_TICKET)
                .where(QR_REISSUE_REQUEST_TICKET.REQUEST_ID.eq(request.getId()))
                .orderBy(QR_REISSUE_REQUEST_TICKET.TICKET_ID)
                .fetch();
        return QrReissueRequest.restore(request.getId(), request.getEventId(), request.getBookingId(), request.getAudienceAccountId(),
                tickets.stream().map(QrReissueRequestTicketRecord::getTicketId).toList(),
                new QrReissueReason(QrReissueReasonKind.valueOf(request.getReasonKind()), request.getReasonText()),
                request.getRequestedAt().toInstant(), QrReissueStatus.valueOf(request.getStatus()),
                request.getReviewedAt() == null ? null : request.getReviewedAt().toInstant(),
                request.getRejectionReason() == null ? null : RejectionReason.of(request.getRejectionReason()),
                tickets.stream().filter(QrReissueRequestTicketRecord::getReissued).map(QrReissueRequestTicketRecord::getTicketId)
                        .collect(Collectors.toSet()));
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
