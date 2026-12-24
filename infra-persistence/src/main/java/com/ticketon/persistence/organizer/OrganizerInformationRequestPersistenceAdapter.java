package com.ticketon.persistence.organizer;

import static com.ticketon.persistence.jooq.Tables.ORGANIZER_INFORMATION_REQUEST;

import com.ticketon.application.organizer.port.out.OrganizerInformationRequestRepository;
import com.ticketon.domain.organizer.InformationProvisionGround;
import com.ticketon.domain.organizer.InformationRequestStatus;
import com.ticketon.domain.organizer.OrganizerInformationRequest;
import com.ticketon.persistence.jooq.tables.records.OrganizerInformationRequestRecord;
import java.time.ZoneOffset;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/** 비사업자 주최자 정보 제공 요청({@code organizer_information_request}). */
@Repository
class OrganizerInformationRequestPersistenceAdapter implements OrganizerInformationRequestRepository {

    private final DSLContext dsl;

    OrganizerInformationRequestPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public OrganizerInformationRequest add(OrganizerInformationRequest newRequest) {
        return dsl.insertInto(ORGANIZER_INFORMATION_REQUEST)
                .set(ORGANIZER_INFORMATION_REQUEST.ORGANIZER_ID, newRequest.organizerId())
                .set(ORGANIZER_INFORMATION_REQUEST.BOOKING_ID, newRequest.bookingId())
                .set(ORGANIZER_INFORMATION_REQUEST.REQUESTER, newRequest.requester())
                .set(ORGANIZER_INFORMATION_REQUEST.CASE_NUMBER, newRequest.caseNumber().orElse(null))
                .set(ORGANIZER_INFORMATION_REQUEST.REGISTERED_AT, newRequest.registeredAt().atOffset(ZoneOffset.UTC))
                .set(ORGANIZER_INFORMATION_REQUEST.STATUS, newRequest.status().name())
                .returning()
                .fetchSingle(OrganizerInformationRequestPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<OrganizerInformationRequest> findById(long id) {
        return dsl.selectFrom(ORGANIZER_INFORMATION_REQUEST).where(ORGANIZER_INFORMATION_REQUEST.ID.eq(id))
                .fetchOptional(OrganizerInformationRequestPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<OrganizerInformationRequest> findByIdForUpdate(long id) {
        return dsl.selectFrom(ORGANIZER_INFORMATION_REQUEST).where(ORGANIZER_INFORMATION_REQUEST.ID.eq(id)).forUpdate()
                .fetchOptional(OrganizerInformationRequestPersistenceAdapter::toDomain);
    }

    @Override
    public void update(OrganizerInformationRequest closedRequest) {
        dsl.update(ORGANIZER_INFORMATION_REQUEST)
                .set(ORGANIZER_INFORMATION_REQUEST.STATUS, closedRequest.status().name())
                .set(ORGANIZER_INFORMATION_REQUEST.CLOSED_AT, closedRequest.closedAt().map(at -> at.atOffset(ZoneOffset.UTC)).orElse(null))
                .set(ORGANIZER_INFORMATION_REQUEST.GROUND, closedRequest.ground().map(Enum::name).orElse(null))
                .set(ORGANIZER_INFORMATION_REQUEST.REJECTION_REASON, closedRequest.rejectionReason().orElse(null))
                .where(ORGANIZER_INFORMATION_REQUEST.ID.eq(closedRequest.id().orElseThrow()))
                .execute();
    }

    private static OrganizerInformationRequest toDomain(OrganizerInformationRequestRecord row) {
        return OrganizerInformationRequest.restore(row.getId(), row.getOrganizerId(), row.getBookingId(), row.getRequester(), row.getCaseNumber(),
                row.getRegisteredAt().toInstant(), InformationRequestStatus.valueOf(row.getStatus()),
                row.getClosedAt() == null ? null : row.getClosedAt().toInstant(),
                row.getGround() == null ? null : InformationProvisionGround.valueOf(row.getGround()), row.getRejectionReason());
    }
}
