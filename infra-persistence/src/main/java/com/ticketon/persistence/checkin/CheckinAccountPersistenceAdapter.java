package com.ticketon.persistence.checkin;

import static com.ticketon.persistence.jooq.Tables.CHECKIN_ACCOUNT;

import com.ticketon.application.checkin.port.out.CheckinAccountRepository;
import com.ticketon.domain.account.PasswordHash;
import com.ticketon.domain.checkin.CheckinAccount;
import com.ticketon.domain.checkin.CheckinLoginId;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 검표 계정 저장소(checkin_account) 어댑터. */
@Component
public class CheckinAccountPersistenceAdapter implements CheckinAccountRepository {

    private final DSLContext dsl;

    public CheckinAccountPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public CheckinAccount add(CheckinAccount account) {
        long id = dsl.insertInto(CHECKIN_ACCOUNT)
                .set(CHECKIN_ACCOUNT.EVENT_ID, account.eventId())
                .set(CHECKIN_ACCOUNT.LOGIN_ID, account.loginId().value())
                .set(CHECKIN_ACCOUNT.PASSWORD_HASH, account.passwordHash().value())
                .returningResult(CHECKIN_ACCOUNT.ID)
                .fetchSingle()
                .value1();
        return CheckinAccount.restore(id, account.eventId(), account.loginId(), account.passwordHash());
    }

    @Override
    public void update(CheckinAccount account) {
        int updated = dsl.update(CHECKIN_ACCOUNT)
                .set(CHECKIN_ACCOUNT.PASSWORD_HASH, account.passwordHash().value())
                .where(CHECKIN_ACCOUNT.ID.eq(account.id().orElseThrow()))
                .execute();
        if (updated == 0) {
            throw new IllegalArgumentException("표에 없는 검표 계정입니다: " + account.id());
        }
    }

    @Override
    public boolean existsByLoginId(CheckinLoginId loginId) {
        return dsl.fetchExists(CHECKIN_ACCOUNT, CHECKIN_ACCOUNT.LOGIN_ID.eq(loginId.value()));
    }

    @Override
    public Optional<CheckinAccount> findByLoginId(CheckinLoginId loginId) {
        return find(CHECKIN_ACCOUNT.LOGIN_ID.eq(loginId.value()));
    }

    @Override
    public Optional<CheckinAccount> findByEventId(long eventId) {
        return find(CHECKIN_ACCOUNT.EVENT_ID.eq(eventId));
    }

    @Override
    public Optional<CheckinAccount> findById(long checkinAccountId) {
        return find(CHECKIN_ACCOUNT.ID.eq(checkinAccountId));
    }

    private Optional<CheckinAccount> find(Condition condition) {
        return dsl.selectFrom(CHECKIN_ACCOUNT).where(condition).fetchOptional(row -> CheckinAccount.restore(row.getId(), row.getEventId(),
                new CheckinLoginId(row.getLoginId()), new PasswordHash(row.getPasswordHash())));
    }
}
