package com.ticketon.persistence.account;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_ACCOUNT;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_BLOCKED_PHONE_NUMBER;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_CONSENT_RECORD;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_SUSPENSION;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.AudiencePersonalInformation;
import com.ticketon.domain.account.AudienceSuspension;
import com.ticketon.domain.account.ConsentItem;
import com.ticketon.domain.account.ConsentRecord;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.EmailAvailability;
import com.ticketon.domain.account.PasswordHash;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.account.PhoneNumberAvailability;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.persistence.jooq.tables.records.AudienceAccountRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.InsertValuesStep4;
import org.jooq.Record1;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/**
 * 관객 계정 저장소(audience_account, audience_consent_record, audience_blocked_phone_number — V2) 어댑터.
 *
 * <h2>번호·이메일 하나에 계정 하나 — 동시 가입 경합</h2>
 * 가입은 "쓸 수 있는지 확인 → 저장" 두 단계라, 같은 번호로 거의 동시에 가입하면 둘 다 확인을 통과할 수 있다.
 * 그래서 마지막 판정은 표의 유일 색인(탈퇴하지 않은 계정 사이에서 번호·소문자 이메일이 하나)이 한다.
 * 저장은 {@code INSERT … ON CONFLICT DO NOTHING}으로 하고, 한 줄도 들어가지 않으면 진 쪽이다.
 * 예외로 받지 않는 이유: PostgreSQL은 문장이 실패하면 그 트랜잭션의 다음 조회를 받지 않아, 어느 칸이 겹쳤는지 다시 볼 수 없다.
 * 진 쪽은 겹친 칸을 다시 조회해 번호면 번호 문구, 이메일이면 이메일 문구의 {@link ConflictException}(409)이 된다.
 * 먼저 들어온 쪽이 아직 커밋하지 않았으면 PostgreSQL이 그 결과를 기다렸다가 판정하므로 둘 다 들어가는 일은 없다.
 * <p>
 * 전화번호 변경(#18)도 같은 유일 색인이 마지막으로 판정한다. UPDATE라 {@code ON CONFLICT}를 쓸 수 없어, 색인에 막히면 PostgreSQL이 그
 * 문장을 거부하고(SQLSTATE 23505) 바꾸는 칸이 번호 하나라 바로 번호 문구의 {@link ConflictException}이 된다. 트랜잭션은 그 뒤 되돌려진다.
 * 같은 번호로 가입하는 쪽과 겹쳐도 같다 — 둘 중 하나만 남는다.
 *
 * <h2>이메일 대소문자</h2>
 * email 칸은 적은 그대로 두고, 비교는 PostgreSQL lower()로 소문자로 바꾼 email_lowercase로 한다. 저장할 때도 같은 lower()로 채워
 * 두 칸이 어긋나지 않는다(표의 CHECK도 같은 식이다). 가입할 때 겹치는지 볼 때와 로그인할 때 계정을 찾을 때 모두 이 칸을 본다.
 */
@Component
public class AudienceAccountPersistenceAdapter implements AudienceAccountRepository {

    private static final String WITHDRAWN = AudienceAccountStatus.WITHDRAWN.name();

    private final DSLContext dsl;

    public AudienceAccountPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public PhoneNumberAvailability phoneNumberAvailability(PhoneNumber phoneNumber) {
        if (isRegistered(phoneNumber)) {
            return PhoneNumberAvailability.ALREADY_REGISTERED;
        }
        if (dsl.fetchExists(AUDIENCE_BLOCKED_PHONE_NUMBER,
                AUDIENCE_BLOCKED_PHONE_NUMBER.PHONE_NUMBER.eq(phoneNumber.digits()))) {
            return PhoneNumberAvailability.BLOCKED;
        }
        return PhoneNumberAvailability.AVAILABLE;
    }

    @Override
    public EmailAvailability emailAvailability(EmailAddress email) {
        return isRegistered(email) ? EmailAvailability.ALREADY_REGISTERED : EmailAvailability.AVAILABLE;
    }

    @Override
    public AudienceAccount add(AudienceAccount newAccount) {
        if (newAccount.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 계정입니다: " + newAccount.id().getAsLong());
        }
        AudiencePersonalInformation personalInformation = newAccount.personalInformation();
        Optional<Long> insertedId = dsl.insertInto(AUDIENCE_ACCOUNT)
                .set(AUDIENCE_ACCOUNT.STATUS, newAccount.status().name())
                .set(AUDIENCE_ACCOUNT.NAME, personalInformation.name())
                .set(AUDIENCE_ACCOUNT.BIRTH_DATE, personalInformation.birthDate())
                .set(AUDIENCE_ACCOUNT.EMAIL, personalInformation.email().value())
                .set(AUDIENCE_ACCOUNT.EMAIL_LOWERCASE, lowercase(personalInformation.email()))
                .set(AUDIENCE_ACCOUNT.PHONE_NUMBER, personalInformation.phoneNumber().digits())
                .set(AUDIENCE_ACCOUNT.PASSWORD_HASH, newAccount.passwordHash().map(PasswordHash::value).orElse(null))
                .set(AUDIENCE_ACCOUNT.SIGNED_UP_AT, toDatabaseTime(newAccount.signedUpAt()))
                .set(AUDIENCE_ACCOUNT.EMAIL_VERIFIED_AT, newAccount.emailVerifiedAt().map(this::toDatabaseTime).orElse(null))
                .onConflictDoNothing()
                .returningResult(AUDIENCE_ACCOUNT.ID)
                .fetchOptional()
                .map(Record1::value1);
        long id = insertedId.orElseThrow(() -> lostSignupRace(personalInformation));
        insertConsentRecords(id, newAccount.consentRecords());
        return findById(id).orElseThrow(() -> new IllegalStateException("방금 저장한 관객 계정을 찾지 못했습니다: " + id));
    }

    @Override
    public Optional<AudienceAccount> findById(long id) {
        return dsl.selectFrom(AUDIENCE_ACCOUNT)
                .where(AUDIENCE_ACCOUNT.ID.eq(id))
                .fetchOptional()
                .map(this::toAccount);
    }

    /** 계정 줄을 {@code SELECT … FOR UPDATE}로 잠근 뒤 동의 기록을 따로 읽는다 — 잠금을 기다린 뒤의 조회라 앞 트랜잭션이 더한 줄까지 보인다. */
    @Override
    public Optional<AudienceAccount> findByIdForUpdate(long id) {
        return dsl.selectFrom(AUDIENCE_ACCOUNT)
                .where(AUDIENCE_ACCOUNT.ID.eq(id))
                .forUpdate()
                .fetchOptional()
                .map(this::toAccount);
    }

    /** 유일 색인(탈퇴하지 않은 계정 사이에서 소문자 이메일이 하나)이 있어 많아야 한 줄이다. */
    @Override
    public Optional<AudienceAccount> findRegisteredByEmail(EmailAddress email) {
        return dsl.selectFrom(AUDIENCE_ACCOUNT)
                .where(AUDIENCE_ACCOUNT.EMAIL_LOWERCASE.eq(lowercase(email)).and(notWithdrawn()))
                .fetchOptional()
                .map(this::toAccount);
    }

    @Override
    public void saveEmailVerification(AudienceAccount verifiedAccount) {
        long id = verifiedAccount.id().orElseThrow(() -> new IllegalArgumentException("저장하지 않은 계정입니다"));
        Instant emailVerifiedAt = verifiedAccount.emailVerifiedAt()
                .orElseThrow(() -> new IllegalArgumentException("이메일 인증을 마치지 않은 계정입니다: " + id));
        int updatedRows = dsl.update(AUDIENCE_ACCOUNT)
                .set(AUDIENCE_ACCOUNT.STATUS, verifiedAccount.status().name())
                .set(AUDIENCE_ACCOUNT.EMAIL_VERIFIED_AT, toDatabaseTime(emailVerifiedAt))
                .where(AUDIENCE_ACCOUNT.ID.eq(id))
                .and(AUDIENCE_ACCOUNT.STATUS.eq(AudienceAccountStatus.PENDING_VERIFICATION.name()))
                .execute();
        if (updatedRows == 0) {
            throw new ConflictException(AccountErrorCode.EMAIL_ALREADY_VERIFIED, "인증 대기가 아니게 된 계정: " + id);
        }
    }

    @Override
    public void savePassword(AudienceAccount changedAccount) {
        long id = changedAccount.id().orElseThrow(() -> new IllegalArgumentException("저장하지 않은 계정입니다"));
        PasswordHash passwordHash = changedAccount.passwordHash()
                .orElseThrow(() -> new IllegalArgumentException("비밀번호를 정하지 않은 계정입니다: " + id));
        int updatedRows = dsl.update(AUDIENCE_ACCOUNT)
                .set(AUDIENCE_ACCOUNT.PASSWORD_HASH, passwordHash.value())
                .where(AUDIENCE_ACCOUNT.ID.eq(id))
                .and(AUDIENCE_ACCOUNT.STATUS.in(AudienceAccountStatus.ACTIVE.name(), AudienceAccountStatus.SUSPENDED.name()))
                .execute();
        if (updatedRows == 0) {
            throw new ConflictException(AccountErrorCode.AUDIENCE_NOT_ACTIVE, "비밀번호를 바꿀 수 없게 된 계정: " + id);
        }
    }

    @Override
    public void savePhoneNumber(AudienceAccount changedAccount) {
        long id = changedAccount.id().orElseThrow(() -> new IllegalArgumentException("저장하지 않은 계정입니다"));
        int updatedRows = updatePhoneNumber(id, changedAccount.personalInformation().phoneNumber());
        if (updatedRows == 0) {
            throw phoneNumberNoLongerChangeable(id);
        }
    }

    @Override
    public void addConsentRecord(long audienceAccountId, ConsentRecord consentRecord) {
        insertConsentRecords(audienceAccountId, List.of(consentRecord));
    }

    @Override
    public Optional<AudienceAccount> findRegisteredByPhoneNumber(PhoneNumber phoneNumber) {
        return dsl.selectFrom(AUDIENCE_ACCOUNT)
                .where(AUDIENCE_ACCOUNT.PHONE_NUMBER.eq(phoneNumber.digits()).and(notWithdrawn()))
                .fetchOptional()
                .map(this::toAccount);
    }

    /** 마지막 이력 한 줄만 바뀐다 — 정지하면 새 줄이 생기고, 해제하면 그 줄에 해제 시각이 찬다. */
    @Override
    public void saveSuspension(AudienceAccount changedAccount) {
        long id = changedAccount.id().orElseThrow(() -> new IllegalArgumentException("저장하지 않은 계정입니다"));
        AudienceSuspension latest = changedAccount.suspensions().getLast();
        dsl.update(AUDIENCE_ACCOUNT)
                .set(AUDIENCE_ACCOUNT.STATUS, changedAccount.status().name())
                .where(AUDIENCE_ACCOUNT.ID.eq(id))
                .execute();
        if (latest.isLifted()) {
            dsl.update(AUDIENCE_SUSPENSION)
                    .set(AUDIENCE_SUSPENSION.LIFTED_AT, toDatabaseTime(latest.liftedAt()))
                    .where(AUDIENCE_SUSPENSION.AUDIENCE_ACCOUNT_ID.eq(id))
                    .and(AUDIENCE_SUSPENSION.LIFTED_AT.isNull())
                    .execute();
        } else {
            dsl.insertInto(AUDIENCE_SUSPENSION)
                    .set(AUDIENCE_SUSPENSION.AUDIENCE_ACCOUNT_ID, id)
                    .set(AUDIENCE_SUSPENSION.REASON, latest.reason())
                    .set(AUDIENCE_SUSPENSION.SUSPENDED_AT, toDatabaseTime(latest.suspendedAt()))
                    .execute();
        }
    }

    @Override
    public void saveWithdrawal(AudienceAccount withdrawnAccount) {
        long id = withdrawnAccount.id().orElseThrow(() -> new IllegalArgumentException("저장하지 않은 계정입니다"));
        Instant withdrawnAt = withdrawnAccount.withdrawnAt()
                .orElseThrow(() -> new IllegalArgumentException("탈퇴하지 않은 계정입니다: " + id));
        int updatedRows = dsl.update(AUDIENCE_ACCOUNT)
                .set(AUDIENCE_ACCOUNT.STATUS, WITHDRAWN)
                .set(AUDIENCE_ACCOUNT.WITHDRAWN_AT, toDatabaseTime(withdrawnAt))
                .setNull(AUDIENCE_ACCOUNT.NAME)
                .setNull(AUDIENCE_ACCOUNT.BIRTH_DATE)
                .setNull(AUDIENCE_ACCOUNT.EMAIL)
                .setNull(AUDIENCE_ACCOUNT.EMAIL_LOWERCASE)
                .setNull(AUDIENCE_ACCOUNT.PHONE_NUMBER)
                .setNull(AUDIENCE_ACCOUNT.PASSWORD_HASH)
                .setNull(AUDIENCE_ACCOUNT.EMAIL_VERIFIED_AT)
                .where(AUDIENCE_ACCOUNT.ID.eq(id))
                .and(notWithdrawn())
                .execute();
        if (updatedRows == 0) {
            throw new ConflictException(AccountErrorCode.AUDIENCE_WITHDRAWN, "탈퇴 경합 — 이미 탈퇴한 계정: " + id);
        }
        dsl.deleteFrom(AUDIENCE_CONSENT_RECORD).where(AUDIENCE_CONSENT_RECORD.AUDIENCE_ACCOUNT_ID.eq(id)).execute();
    }

    @Override
    public void blockPhoneNumber(PhoneNumber phoneNumber, Instant blockedAt) {
        dsl.insertInto(AUDIENCE_BLOCKED_PHONE_NUMBER)
                .set(AUDIENCE_BLOCKED_PHONE_NUMBER.PHONE_NUMBER, phoneNumber.digits())
                .set(AUDIENCE_BLOCKED_PHONE_NUMBER.BLOCKED_AT, toDatabaseTime(blockedAt))
                .onConflictDoNothing()
                .execute();
    }

    /**
     * 활동 중인 계정의 번호만 바꾼다 — 이용 정지 중에는 바꿀 수 없다(정지 회피 방지, docs/01 "관객 이용 정지"). 번호 유일 색인에 막히면 번호
     * 문구의 충돌로 바꾼다 — 바꾸는 칸이 번호 하나라 겹친 칸을 다시 볼 필요가 없다. 그 밖의 오류는 그대로 내보낸다.
     */
    private int updatePhoneNumber(long id, PhoneNumber phoneNumber) {
        try {
            return dsl.update(AUDIENCE_ACCOUNT)
                    .set(AUDIENCE_ACCOUNT.PHONE_NUMBER, phoneNumber.digits())
                    .where(AUDIENCE_ACCOUNT.ID.eq(id))
                    .and(AUDIENCE_ACCOUNT.STATUS.eq(AudienceAccountStatus.ACTIVE.name()))
                    .execute();
        } catch (RuntimeException exception) {
            if (UniqueViolation.isCauseOf(exception)) {
                throw new ConflictException(AccountErrorCode.PHONE_NUMBER_ALREADY_REGISTERED,
                        "전화번호 변경 경합 — 다른 계정이 같은 번호를 먼저 저장함 (계정 " + id + ")");
            }
            throw exception;
        }
    }

    /**
     * 번호를 바꾸지 못한 까닭 — 그 사이 이용 정지됐으면 정지 문구, 탈퇴했으면 활동 중이 아니라는 문구. 막힌 것은 조건부 UPDATE가 0줄을 바꾼
     * 것이지 문장이 거부된 것이 아니라 다시 조회할 수 있다.
     */
    private ConflictException phoneNumberNoLongerChangeable(long id) {
        String storedStatus = dsl.select(AUDIENCE_ACCOUNT.STATUS).from(AUDIENCE_ACCOUNT).where(AUDIENCE_ACCOUNT.ID.eq(id))
                .fetchOptional(AUDIENCE_ACCOUNT.STATUS).orElse(WITHDRAWN);
        AccountErrorCode errorCode = AudienceAccountStatus.SUSPENDED.name().equals(storedStatus)
                ? AccountErrorCode.AUDIENCE_SUSPENDED : AccountErrorCode.AUDIENCE_NOT_ACTIVE;
        return new ConflictException(errorCode, "전화번호를 바꿀 수 없게 된 계정: " + id + " (" + storedStatus + ")");
    }

    private boolean isRegistered(PhoneNumber phoneNumber) {
        return dsl.fetchExists(AUDIENCE_ACCOUNT,
                AUDIENCE_ACCOUNT.PHONE_NUMBER.eq(phoneNumber.digits()).and(notWithdrawn()));
    }

    private boolean isRegistered(EmailAddress email) {
        return dsl.fetchExists(AUDIENCE_ACCOUNT,
                AUDIENCE_ACCOUNT.EMAIL_LOWERCASE.eq(lowercase(email)).and(notWithdrawn()));
    }

    /** 유일 색인에 막혀 저장하지 못했을 때 — 겹친 칸을 다시 보고 그 칸의 문구로 알린다. 번호를 먼저 본다(가입 규칙과 같은 순서). */
    private RuntimeException lostSignupRace(AudiencePersonalInformation personalInformation) {
        if (isRegistered(personalInformation.phoneNumber())) {
            return new ConflictException(AccountErrorCode.PHONE_NUMBER_ALREADY_REGISTERED, "동시 가입 경합 — 번호가 먼저 저장됨");
        }
        if (isRegistered(personalInformation.email())) {
            return new ConflictException(AccountErrorCode.AUDIENCE_EMAIL_ALREADY_REGISTERED, "동시 가입 경합 — 이메일이 먼저 저장됨");
        }
        return new IllegalStateException("관객 계정을 저장하지 못했는데 겹치는 번호·이메일이 없습니다");
    }

    private void insertConsentRecords(long accountId, List<ConsentRecord> consentRecords) {
        if (consentRecords.isEmpty()) {
            return;
        }
        InsertValuesStep4<?, Long, String, Boolean, OffsetDateTime> insert = dsl.insertInto(AUDIENCE_CONSENT_RECORD,
                AUDIENCE_CONSENT_RECORD.AUDIENCE_ACCOUNT_ID, AUDIENCE_CONSENT_RECORD.ITEM, AUDIENCE_CONSENT_RECORD.AGREED,
                AUDIENCE_CONSENT_RECORD.RECORDED_AT);
        for (ConsentRecord consentRecord : consentRecords) {
            insert = insert.values(accountId, consentRecord.item().name(), consentRecord.agreed(),
                    toDatabaseTime(consentRecord.recordedAt()));
        }
        insert.execute();
    }

    private AudienceAccount toAccount(AudienceAccountRecord account) {
        if (WITHDRAWN.equals(account.getStatus())) {
            return AudienceAccount.restoreWithdrawn(account.getId(), account.getSignedUpAt().toInstant(), account.getWithdrawnAt().toInstant());
        }
        AudiencePersonalInformation personalInformation = new AudiencePersonalInformation(account.getName(),
                account.getBirthDate(), new EmailAddress(account.getEmail()), new PhoneNumber(account.getPhoneNumber()));
        Instant emailVerifiedAt = account.getEmailVerifiedAt() == null ? null : account.getEmailVerifiedAt().toInstant();
        PasswordHash passwordHash = account.getPasswordHash() == null ? null : new PasswordHash(account.getPasswordHash());
        return AudienceAccount.restore(account.getId(), personalInformation, passwordHash,
                account.getSignedUpAt().toInstant(), consentRecordsOf(account.getId()),
                AudienceAccountStatus.valueOf(account.getStatus()), emailVerifiedAt, suspensionsOf(account.getId()));
    }

    /** 일어난 순서대로. */
    private List<AudienceSuspension> suspensionsOf(long accountId) {
        return dsl.selectFrom(AUDIENCE_SUSPENSION)
                .where(AUDIENCE_SUSPENSION.AUDIENCE_ACCOUNT_ID.eq(accountId))
                .orderBy(AUDIENCE_SUSPENSION.ID)
                .fetch(row -> new AudienceSuspension(row.getReason(), row.getSuspendedAt().toInstant(),
                        row.getLiftedAt() == null ? null : row.getLiftedAt().toInstant()));
    }

    /** 일어난 순서대로 — 일시가 같으면 먼저 넣은 줄이 앞이다. */
    private List<ConsentRecord> consentRecordsOf(long accountId) {
        return dsl.selectFrom(AUDIENCE_CONSENT_RECORD)
                .where(AUDIENCE_CONSENT_RECORD.AUDIENCE_ACCOUNT_ID.eq(accountId))
                .orderBy(AUDIENCE_CONSENT_RECORD.RECORDED_AT, AUDIENCE_CONSENT_RECORD.ID)
                .fetch(consentRecord -> new ConsentRecord(ConsentItem.valueOf(consentRecord.getItem()),
                        consentRecord.getAgreed(), consentRecord.getRecordedAt().toInstant()));
    }

    private static Condition notWithdrawn() {
        return AUDIENCE_ACCOUNT.STATUS.ne(WITHDRAWN);
    }

    private static Field<String> lowercase(EmailAddress email) {
        return DSL.lower(DSL.val(email.value()));
    }

    private OffsetDateTime toDatabaseTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
