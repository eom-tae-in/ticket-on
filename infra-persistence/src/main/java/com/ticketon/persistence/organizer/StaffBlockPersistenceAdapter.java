package com.ticketon.persistence.organizer;

import static com.ticketon.persistence.jooq.Tables.STAFF_BLOCK;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.val;

import com.ticketon.application.organizer.port.out.StaffBlockRepository;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.organizer.StaffBlock;
import com.ticketon.domain.organizer.StaffRole;
import com.ticketon.persistence.jooq.tables.records.StaffBlockRecord;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.springframework.stereotype.Repository;

/** 차단한 사람({@code staff_block}). */
@Repository
class StaffBlockPersistenceAdapter implements StaffBlockRepository {

    private final DSLContext dsl;

    StaffBlockPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void add(StaffBlock newBlock) {
        dsl.insertInto(STAFF_BLOCK)
                .set(STAFF_BLOCK.STAFF_ACCOUNT_ID, newBlock.staffAccountId())
                .set(STAFF_BLOCK.ORGANIZER_ID, newBlock.organizerId())
                .set(STAFF_BLOCK.ROLE, newBlock.role().name())
                .set(STAFF_BLOCK.NAME, newBlock.name())
                .set(STAFF_BLOCK.EMAIL, newBlock.email().value())
                .set(STAFF_BLOCK.EMAIL_LOWERCASE, lowercase(newBlock.email()))
                .set(STAFF_BLOCK.BLOCKED_AT, newBlock.blockedAt().atOffset(ZoneOffset.UTC))
                .execute();
    }

    @Override
    public boolean isBlocked(EmailAddress email) {
        return dsl.fetchExists(STAFF_BLOCK, STAFF_BLOCK.EMAIL_LOWERCASE.eq(lowercase(email))
                .and(STAFF_BLOCK.LIFTED_AT.isNull()));
    }

    @Override
    public Optional<StaffBlock> findActiveByIdForUpdate(long id) {
        return dsl.selectFrom(STAFF_BLOCK)
                .where(STAFF_BLOCK.ID.eq(id))
                .and(STAFF_BLOCK.LIFTED_AT.isNull())
                .forUpdate()
                .fetchOptional(StaffBlockPersistenceAdapter::toDomain);
    }

    @Override
    public List<StaffBlock> findActive() {
        return dsl.selectFrom(STAFF_BLOCK)
                .where(STAFF_BLOCK.LIFTED_AT.isNull())
                .orderBy(STAFF_BLOCK.ID.desc())
                .fetch(StaffBlockPersistenceAdapter::toDomain);
    }

    @Override
    public void saveLift(StaffBlock lifted) {
        dsl.update(STAFF_BLOCK)
                .set(STAFF_BLOCK.LIFTED_AT, lifted.liftedAt().orElseThrow().atOffset(ZoneOffset.UTC))
                .where(STAFF_BLOCK.ID.eq(lifted.id().orElseThrow()))
                .execute();
    }

    /** 앱이 아니라 PostgreSQL의 lower()로 바꾼다 — 채울 때와 찾을 때, CHECK가 모두 같은 규칙을 쓴다. */
    private static Field<String> lowercase(EmailAddress email) {
        return lower(val(email.value()));
    }

    private static StaffBlock toDomain(StaffBlockRecord row) {
        return StaffBlock.restore(row.getId(), row.getStaffAccountId(), row.getOrganizerId(), StaffRole.valueOf(row.getRole()), row.getName(),
                new EmailAddress(row.getEmail()), row.getBlockedAt().toInstant(), null);
    }
}
