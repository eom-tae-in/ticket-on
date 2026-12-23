package com.ticketon.persistence.account;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_CONSENT_RECORD;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_EMAIL_VERIFICATION_TOKEN;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_OAUTH_LINK;
import static com.ticketon.persistence.jooq.Tables.STAFF_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.STAFF_EMAIL_VERIFICATION_TOKEN;

import com.ticketon.application.account.port.out.UnverifiedSignUpRepository;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.StaffAccountStatus;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 제때 인증하지 않은 가입 지우기(audience_account, staff_account와 딸린 표) 어댑터.
 *
 * <h2>인증 · 다시 보내기와 엇갈릴 때</h2>
 * 지울 계정 줄을 먼저 잠그고, <b>잠근 뒤에 조건을 다시 본다.</b> 고르는 사이 인증 메일을 다시 보냈다면 새 링크는 다른 표의 줄이라, 처음 조회가 보지
 * 못했을 수 있기 때문이다. 다른 요청이 잠가 둔 계정(지금 다시 보내거나 인증하는 중)은 기다리지 않고 건너뛴다 — 다음 실행이 다시 본다.
 */
@Component
public class UnverifiedSignUpPersistenceAdapter implements UnverifiedSignUpRepository {

    private final DSLContext dsl;

    public UnverifiedSignUpPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public int deleteExpiredAudienceSignUps(Instant now) {
        Condition expired = AUDIENCE_ACCOUNT.STATUS.eq(AudienceAccountStatus.PENDING_VERIFICATION.name())
                .and(DSL.notExists(DSL.selectOne().from(AUDIENCE_EMAIL_VERIFICATION_TOKEN)
                        .where(AUDIENCE_EMAIL_VERIFICATION_TOKEN.AUDIENCE_ACCOUNT_ID.eq(AUDIENCE_ACCOUNT.ID))
                        .and(AUDIENCE_EMAIL_VERIFICATION_TOKEN.EXPIRES_AT.gt(toDatabaseTime(now)))));
        List<Long> lockedIds = dsl.select(AUDIENCE_ACCOUNT.ID).from(AUDIENCE_ACCOUNT).where(expired)
                .forUpdate().of(AUDIENCE_ACCOUNT).skipLocked()
                .fetch(AUDIENCE_ACCOUNT.ID);
        List<Long> ids = dsl.select(AUDIENCE_ACCOUNT.ID).from(AUDIENCE_ACCOUNT)
                .where(AUDIENCE_ACCOUNT.ID.in(lockedIds)).and(expired)
                .fetch(AUDIENCE_ACCOUNT.ID);
        dsl.deleteFrom(AUDIENCE_EMAIL_VERIFICATION_TOKEN)
                .where(AUDIENCE_EMAIL_VERIFICATION_TOKEN.AUDIENCE_ACCOUNT_ID.in(ids)).execute();
        dsl.deleteFrom(AUDIENCE_CONSENT_RECORD).where(AUDIENCE_CONSENT_RECORD.AUDIENCE_ACCOUNT_ID.in(ids)).execute();
        dsl.deleteFrom(AUDIENCE_OAUTH_LINK).where(AUDIENCE_OAUTH_LINK.AUDIENCE_ACCOUNT_ID.in(ids)).execute();
        return dsl.deleteFrom(AUDIENCE_ACCOUNT).where(AUDIENCE_ACCOUNT.ID.in(ids)).execute();
    }

    @Override
    public int deleteExpiredStaffSignUps(Instant now) {
        Condition expired = STAFF_ACCOUNT.STATUS.eq(StaffAccountStatus.PENDING_VERIFICATION.name())
                .and(DSL.notExists(DSL.selectOne().from(STAFF_EMAIL_VERIFICATION_TOKEN)
                        .where(STAFF_EMAIL_VERIFICATION_TOKEN.STAFF_ACCOUNT_ID.eq(STAFF_ACCOUNT.ID))
                        .and(STAFF_EMAIL_VERIFICATION_TOKEN.EXPIRES_AT.gt(toDatabaseTime(now)))));
        List<Long> lockedIds = dsl.select(STAFF_ACCOUNT.ID).from(STAFF_ACCOUNT).where(expired)
                .forUpdate().of(STAFF_ACCOUNT).skipLocked()
                .fetch(STAFF_ACCOUNT.ID);
        List<Long> ids = dsl.select(STAFF_ACCOUNT.ID).from(STAFF_ACCOUNT)
                .where(STAFF_ACCOUNT.ID.in(lockedIds)).and(expired)
                .fetch(STAFF_ACCOUNT.ID);
        dsl.deleteFrom(STAFF_EMAIL_VERIFICATION_TOKEN)
                .where(STAFF_EMAIL_VERIFICATION_TOKEN.STAFF_ACCOUNT_ID.in(ids)).execute();
        return dsl.deleteFrom(STAFF_ACCOUNT).where(STAFF_ACCOUNT.ID.in(ids)).execute();
    }

    private static OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
