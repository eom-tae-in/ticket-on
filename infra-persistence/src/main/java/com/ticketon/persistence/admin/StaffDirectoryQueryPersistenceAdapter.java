package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.ORGANIZER;
import static com.ticketon.persistence.jooq.Tables.STAFF_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.STAFF_MEMBERSHIP;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.val;

import com.ticketon.application.admin.port.out.StaffDirectoryQueryPort;
import com.ticketon.application.admin.query.FoundStaff;
import com.ticketon.application.admin.query.FoundStaff.Affiliation;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.Nickname;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.organizer.StaffRole;
import java.util.List;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 관리자 운영진 찾기({@link StaffDirectoryQueryPort}). */
@Component
class StaffDirectoryQueryPersistenceAdapter implements StaffDirectoryQueryPort {

    private final DSLContext dsl;

    StaffDirectoryQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Optional<FoundStaff> findByNickname(Nickname nickname) {
        return find(STAFF_ACCOUNT.NICKNAME.eq(nickname.value()));
    }

    @Override
    public Optional<FoundStaff> findByEmail(EmailAddress email) {
        return find(STAFF_ACCOUNT.EMAIL_LOWERCASE.eq(lower(val(email.value()))));
    }

    private Optional<FoundStaff> find(Condition condition) {
        return dsl.select(STAFF_ACCOUNT.ID, STAFF_ACCOUNT.NICKNAME, STAFF_ACCOUNT.EMAIL, STAFF_ACCOUNT.INTRODUCTION)
                .from(STAFF_ACCOUNT)
                .where(condition)
                .fetchOptional(row -> new FoundStaff(row.value1(), row.value2(), row.value3(), row.value4(), affiliationsOf(row.value1())));
    }

    private List<Affiliation> affiliationsOf(long staffAccountId) {
        return dsl.select(ORGANIZER.ID, ORGANIZER.NAME, ORGANIZER.STATUS, STAFF_MEMBERSHIP.ROLE, STAFF_MEMBERSHIP.STARTED_AT,
                        STAFF_MEMBERSHIP.ENDED_AT)
                .from(STAFF_MEMBERSHIP)
                .join(ORGANIZER).on(ORGANIZER.ID.eq(STAFF_MEMBERSHIP.ORGANIZER_ID))
                .where(STAFF_MEMBERSHIP.STAFF_ACCOUNT_ID.eq(staffAccountId))
                .orderBy(STAFF_MEMBERSHIP.ENDED_AT.desc().nullsFirst(), STAFF_MEMBERSHIP.ID.desc())
                .fetch(row -> new Affiliation(row.value1(), row.value2(), OrganizerStatus.valueOf(row.value3()), StaffRole.valueOf(row.value4()),
                        row.value5().toInstant(), row.value6() == null ? null : row.value6().toInstant()));
    }
}
