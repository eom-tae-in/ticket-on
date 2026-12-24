package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_BLOCKED_PHONE_NUMBER;
import static com.ticketon.persistence.jooq.Tables.ORGANIZER_SUSPENSION;
import static com.ticketon.persistence.jooq.tables.Organizer.ORGANIZER;
import static com.ticketon.persistence.jooq.tables.OrganizerApplication.ORGANIZER_APPLICATION;

import com.ticketon.application.admin.port.out.BlockListQueryPort;
import com.ticketon.application.admin.query.BlockedOrganizer;
import com.ticketon.application.admin.query.BlockedPhoneNumber;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.organizer.OrganizerApplicationStatus;
import com.ticketon.domain.organizer.SuspensionStage;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/** 차단 목록({@link BlockListQueryPort}). */
@Component
class BlockListQueryPersistenceAdapter implements BlockListQueryPort {

    private final DSLContext dsl;

    BlockListQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<BlockedOrganizer> findPermanentlySuspendedOrganizers() {
        return dsl.select(ORGANIZER.ID, ORGANIZER.NAME, ORGANIZER_SUSPENSION.REASON, ORGANIZER_APPLICATION.CONTACT_PHONE_NUMBER,
                        ORGANIZER_APPLICATION.EMAIL, ORGANIZER_SUSPENSION.SUSPENDED_AT)
                .from(ORGANIZER_SUSPENSION)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(ORGANIZER_SUSPENSION.ORGANIZER_ID))
                .join(ORGANIZER_APPLICATION).on(ORGANIZER_APPLICATION.ID.eq(DSL.field(DSL.select(DSL.max(ORGANIZER_APPLICATION.as("latest").ID))
                        .from(ORGANIZER_APPLICATION.as("latest"))
                        .where(ORGANIZER_APPLICATION.as("latest").ORGANIZER_ID.eq(ORGANIZER.ID))
                        .and(ORGANIZER_APPLICATION.as("latest").STATUS.eq(OrganizerApplicationStatus.APPROVED.name())))))
                .where(ORGANIZER_SUSPENSION.STAGE.eq(SuspensionStage.PERMANENT.name()))
                .and(ORGANIZER_SUSPENSION.ENDED_AT.isNull())
                .orderBy(ORGANIZER_SUSPENSION.ID.desc())
                .fetch(row -> new BlockedOrganizer(row.value1(), row.value2(), row.value3(), row.value4(), row.value5(), row.value6().toInstant()));
    }

    @Override
    public List<BlockedPhoneNumber> findBlockedPhoneNumbers() {
        return dsl.selectFrom(AUDIENCE_BLOCKED_PHONE_NUMBER)
                .orderBy(AUDIENCE_BLOCKED_PHONE_NUMBER.BLOCKED_AT.desc())
                .fetch(row -> new BlockedPhoneNumber(new PhoneNumber(row.getPhoneNumber()), row.getBlockedAt().toInstant()));
    }
}
