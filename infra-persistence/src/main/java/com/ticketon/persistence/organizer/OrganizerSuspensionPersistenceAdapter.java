package com.ticketon.persistence.organizer;

import static com.ticketon.persistence.jooq.Tables.ORGANIZER_SUSPENSION;

import com.ticketon.application.organizer.port.out.OrganizerSuspensionRepository;
import com.ticketon.domain.organizer.OrganizerSuspension;
import com.ticketon.domain.organizer.SuspensionStage;
import com.ticketon.persistence.jooq.tables.records.OrganizerSuspensionRecord;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/** 주최자 정지 기록({@code organizer_suspension}). */
@Repository
class OrganizerSuspensionPersistenceAdapter implements OrganizerSuspensionRepository {

    private final DSLContext dsl;

    OrganizerSuspensionPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void add(OrganizerSuspension newSuspension) {
        dsl.insertInto(ORGANIZER_SUSPENSION)
                .set(ORGANIZER_SUSPENSION.ORGANIZER_ID, newSuspension.organizerId())
                .set(ORGANIZER_SUSPENSION.STAGE, newSuspension.stage().name())
                .set(ORGANIZER_SUSPENSION.REASON, newSuspension.reason())
                .set(ORGANIZER_SUSPENSION.SUSPENDED_AT, newSuspension.suspendedAt().atOffset(ZoneOffset.UTC))
                .execute();
    }

    @Override
    public Optional<OrganizerSuspension> findActive(long organizerId) {
        return dsl.selectFrom(ORGANIZER_SUSPENSION)
                .where(ORGANIZER_SUSPENSION.ORGANIZER_ID.eq(organizerId))
                .and(ORGANIZER_SUSPENSION.ENDED_AT.isNull())
                .fetchOptional(OrganizerSuspensionPersistenceAdapter::toDomain);
    }

    @Override
    public List<OrganizerSuspension> findByOrganizerId(long organizerId) {
        return dsl.selectFrom(ORGANIZER_SUSPENSION)
                .where(ORGANIZER_SUSPENSION.ORGANIZER_ID.eq(organizerId))
                .orderBy(ORGANIZER_SUSPENSION.ID)
                .fetch(OrganizerSuspensionPersistenceAdapter::toDomain);
    }

    @Override
    public void saveEnd(OrganizerSuspension ended) {
        dsl.update(ORGANIZER_SUSPENSION)
                .set(ORGANIZER_SUSPENSION.ENDED_AT, ended.endedAt().orElseThrow().atOffset(ZoneOffset.UTC))
                .where(ORGANIZER_SUSPENSION.ID.eq(ended.id().orElseThrow()))
                .execute();
    }

    private static OrganizerSuspension toDomain(OrganizerSuspensionRecord row) {
        return OrganizerSuspension.restore(row.getId(), row.getOrganizerId(), SuspensionStage.valueOf(row.getStage()), row.getReason(),
                row.getSuspendedAt().toInstant(), Optional.ofNullable(row.getEndedAt()).map(OffsetDateTime::toInstant).orElse(null));
    }
}
