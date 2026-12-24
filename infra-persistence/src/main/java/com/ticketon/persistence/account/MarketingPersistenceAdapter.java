package com.ticketon.persistence.account;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_CONSENT_RECORD;
import static com.ticketon.persistence.jooq.Tables.MARKETING_MAIL;
import static com.ticketon.persistence.jooq.Tables.MARKETING_MAIL_WAITING;
import static com.ticketon.persistence.jooq.Tables.MARKETING_RECONFIRMATION;
import static com.ticketon.persistence.jooq.Tables.MARKETING_UNSUBSCRIBE_KEY;
import static org.jooq.impl.DSL.any;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.val;

import com.ticketon.application.account.port.out.MarketingMailRepository;
import com.ticketon.application.account.port.out.MarketingReconfirmationRepository;
import com.ticketon.application.account.port.out.MarketingUnsubscribeKeyRepository;
import com.ticketon.application.account.query.AddedMarketingMail;
import com.ticketon.application.account.query.SentMarketingMail;
import com.ticketon.application.account.query.WaitingMarketingMail;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.ConsentItem;
import com.ticketon.domain.account.MarketingUnsubscribeKey;
import com.ticketon.domain.notification.MarketingMail;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.springframework.stereotype.Component;

/** 광고 메일과 받을 사람, 수신 거부 열쇠, 2년 재확인(V62). 지금 동의했는지는 마케팅 수신의 가장 최근 동의 기록이 정한다. */
@Component
class MarketingPersistenceAdapter implements MarketingMailRepository, MarketingUnsubscribeKeyRepository, MarketingReconfirmationRepository {

    /** 같은 시각이면 나중에 남긴 줄이 지금 상태다. 도메인의 latestConsent와 같다. */
    private static final Field<Long> LATEST_CONSENT_ID = field(select(AUDIENCE_CONSENT_RECORD.ID)
            .from(AUDIENCE_CONSENT_RECORD)
            .where(AUDIENCE_CONSENT_RECORD.AUDIENCE_ACCOUNT_ID.eq(AUDIENCE_ACCOUNT.ID))
            .and(AUDIENCE_CONSENT_RECORD.ITEM.eq(ConsentItem.MARKETING.name()))
            .orderBy(AUDIENCE_CONSENT_RECORD.RECORDED_AT.desc(), AUDIENCE_CONSENT_RECORD.ID.desc())
            .limit(1));

    private static final Condition LATEST_AGREEMENT = AUDIENCE_CONSENT_RECORD.ID.eq(LATEST_CONSENT_ID).and(AUDIENCE_CONSENT_RECORD.AGREED);

    private static final Condition RECIPIENT = AUDIENCE_ACCOUNT.STATUS.eq(AudienceAccountStatus.ACTIVE.name());

    private final DSLContext dsl;

    MarketingPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public int countRecipients() {
        return dsl.fetchCount(AUDIENCE_ACCOUNT.join(AUDIENCE_CONSENT_RECORD).on(LATEST_AGREEMENT), RECIPIENT);
    }

    @Override
    public boolean existsSame(MarketingMail mail, Instant since) {
        return dsl.fetchExists(MARKETING_MAIL, MARKETING_MAIL.REQUESTED_AT.ge(utc(since)).and(MARKETING_MAIL.TITLE.eq(mail.title()))
                .and(MARKETING_MAIL.BODY.eq(mail.body())));
    }

    @Override
    public Optional<AddedMarketingMail> add(MarketingMail mail, long adminAccountId, Instant now) {
        List<Long> recipients = dsl.select(AUDIENCE_ACCOUNT.ID)
                .from(AUDIENCE_ACCOUNT.join(AUDIENCE_CONSENT_RECORD).on(LATEST_AGREEMENT))
                .where(RECIPIENT)
                .fetch(AUDIENCE_ACCOUNT.ID);
        if (recipients.isEmpty()) {
            return Optional.empty();
        }
        long id = dsl.insertInto(MARKETING_MAIL)
                .set(MARKETING_MAIL.TITLE, mail.title())
                .set(MARKETING_MAIL.BODY, mail.body())
                .set(MARKETING_MAIL.RECIPIENTS, recipients.size())
                .set(MARKETING_MAIL.ADMIN_ACCOUNT_ID, adminAccountId)
                .set(MARKETING_MAIL.REQUESTED_AT, utc(now))
                .returningResult(MARKETING_MAIL.ID)
                .fetchSingle()
                .value1();
        dsl.insertInto(MARKETING_MAIL_WAITING, MARKETING_MAIL_WAITING.MARKETING_MAIL_ID, MARKETING_MAIL_WAITING.AUDIENCE_ACCOUNT_ID)
                .select(select(val(id), AUDIENCE_ACCOUNT.ID).from(AUDIENCE_ACCOUNT)
                        .where(AUDIENCE_ACCOUNT.ID.eq(any(recipients.toArray(Long[]::new)))))
                .execute();
        return Optional.of(new AddedMarketingMail(id, recipients.size()));
    }

    @Override
    public List<SentMarketingMail> findRecent(int limit) {
        Field<Integer> waiting = field(selectCount().from(MARKETING_MAIL_WAITING)
                .where(MARKETING_MAIL_WAITING.MARKETING_MAIL_ID.eq(MARKETING_MAIL.ID))).as("waiting");
        return dsl.select(MARKETING_MAIL.ID, MARKETING_MAIL.TITLE, MARKETING_MAIL.RECIPIENTS, waiting, MARKETING_MAIL.REQUESTED_AT)
                .from(MARKETING_MAIL)
                .orderBy(MARKETING_MAIL.ID.desc())
                .limit(limit)
                .fetch(row -> new SentMarketingMail(row.value1(), row.value2(), row.value3(), row.value4(), row.value5().toInstant()));
    }

    @Override
    public List<WaitingMarketingMail> findWaiting(int limit) {
        return dsl.select(MARKETING_MAIL.ID, MARKETING_MAIL_WAITING.AUDIENCE_ACCOUNT_ID, MARKETING_MAIL.TITLE, MARKETING_MAIL.BODY)
                .from(MARKETING_MAIL_WAITING)
                .join(MARKETING_MAIL).on(MARKETING_MAIL.ID.eq(MARKETING_MAIL_WAITING.MARKETING_MAIL_ID))
                .orderBy(MARKETING_MAIL.ID, MARKETING_MAIL_WAITING.AUDIENCE_ACCOUNT_ID)
                .limit(limit)
                .fetch(row -> new WaitingMarketingMail(row.value1(), row.value2(), new MarketingMail(row.value3(), row.value4())));
    }

    @Override
    public boolean removeWaiting(WaitingMarketingMail waiting) {
        return dsl.deleteFrom(MARKETING_MAIL_WAITING)
                .where(MARKETING_MAIL_WAITING.MARKETING_MAIL_ID.eq(waiting.marketingMailId()))
                .and(MARKETING_MAIL_WAITING.AUDIENCE_ACCOUNT_ID.eq(waiting.audienceAccountId()))
                .execute() == 1;
    }

    @Override
    public MarketingUnsubscribeKey findOrAdd(long audienceAccountId, MarketingUnsubscribeKey newKey) {
        dsl.insertInto(MARKETING_UNSUBSCRIBE_KEY)
                .set(MARKETING_UNSUBSCRIBE_KEY.AUDIENCE_ACCOUNT_ID, audienceAccountId)
                .set(MARKETING_UNSUBSCRIBE_KEY.UNSUBSCRIBE_KEY, newKey.value())
                .onConflict(MARKETING_UNSUBSCRIBE_KEY.AUDIENCE_ACCOUNT_ID)
                .doNothing()
                .execute();
        return new MarketingUnsubscribeKey(dsl.select(MARKETING_UNSUBSCRIBE_KEY.UNSUBSCRIBE_KEY)
                .from(MARKETING_UNSUBSCRIBE_KEY)
                .where(MARKETING_UNSUBSCRIBE_KEY.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                .fetchSingle()
                .value1());
    }

    @Override
    public OptionalLong findAccountId(MarketingUnsubscribeKey key) {
        return dsl.select(MARKETING_UNSUBSCRIBE_KEY.AUDIENCE_ACCOUNT_ID)
                .from(MARKETING_UNSUBSCRIBE_KEY)
                .where(MARKETING_UNSUBSCRIBE_KEY.UNSUBSCRIBE_KEY.eq(key.value()))
                .fetchOptional()
                .map(row -> OptionalLong.of(row.value1()))
                .orElseGet(OptionalLong::empty);
    }

    @Override
    public List<Long> findDueAccountIds(Instant cutoff) {
        return dsl.select(AUDIENCE_ACCOUNT.ID)
                .from(AUDIENCE_ACCOUNT.join(AUDIENCE_CONSENT_RECORD).on(LATEST_AGREEMENT))
                .where(AUDIENCE_ACCOUNT.STATUS.in(AudienceAccountStatus.ACTIVE.name(), AudienceAccountStatus.SUSPENDED.name()))
                .and(AUDIENCE_CONSENT_RECORD.RECORDED_AT.lt(utc(cutoff)))
                .and(notExists(selectOne().from(MARKETING_RECONFIRMATION)
                        .where(MARKETING_RECONFIRMATION.AUDIENCE_ACCOUNT_ID.eq(AUDIENCE_ACCOUNT.ID))
                        .and(MARKETING_RECONFIRMATION.NOTIFIED_AT.ge(utc(cutoff)))))
                .orderBy(AUDIENCE_ACCOUNT.ID)
                .fetch(AUDIENCE_ACCOUNT.ID);
    }

    @Override
    public Optional<Instant> findLastNotifiedAt(long audienceAccountId) {
        return Optional.ofNullable(dsl.select(max(MARKETING_RECONFIRMATION.NOTIFIED_AT))
                .from(MARKETING_RECONFIRMATION)
                .where(MARKETING_RECONFIRMATION.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                .fetchSingle()
                .value1()).map(OffsetDateTime::toInstant);
    }

    @Override
    public void add(long audienceAccountId, Instant notifiedAt) {
        dsl.insertInto(MARKETING_RECONFIRMATION)
                .set(MARKETING_RECONFIRMATION.AUDIENCE_ACCOUNT_ID, audienceAccountId)
                .set(MARKETING_RECONFIRMATION.NOTIFIED_AT, utc(notifiedAt))
                .execute();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
