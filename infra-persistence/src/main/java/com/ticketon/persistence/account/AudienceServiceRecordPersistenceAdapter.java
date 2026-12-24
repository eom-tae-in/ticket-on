package com.ticketon.persistence.account;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_EMAIL_VERIFICATION_TOKEN;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_NOTIFICATION_INBOX;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_NOTIFICATION_PREFERENCE;
import static com.ticketon.persistence.jooq.Tables.AUDIENCE_OAUTH_LINK;
import static com.ticketon.persistence.jooq.Tables.DAY_BEFORE_REMINDER;
import static com.ticketon.persistence.jooq.Tables.EVENT_OPEN_ALERT;
import static com.ticketon.persistence.jooq.Tables.MARKETING_MAIL_WAITING;
import static com.ticketon.persistence.jooq.Tables.MARKETING_RECONFIRMATION;
import static com.ticketon.persistence.jooq.Tables.MARKETING_UNSUBSCRIBE_KEY;
import static com.ticketon.persistence.jooq.Tables.NOTIFICATION_SEND_RECORD;

import com.ticketon.application.account.port.out.AudienceServiceRecordRepository;
import com.ticketon.domain.account.AudiencePersonalInformation;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.RecipientSide;
import java.util.Arrays;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 탈퇴한 관객이 남긴 서비스 기록 지우기. 같은 이메일을 쓰는 운영진의 발송 이력은 관객에게 가는 종류만 골라 남긴다. */
@Component
public class AudienceServiceRecordPersistenceAdapter implements AudienceServiceRecordRepository {

    private static final List<String> AUDIENCE_KINDS = Arrays.stream(NotificationKind.values())
            .filter(kind -> kind.side() == RecipientSide.AUDIENCE)
            .map(NotificationKind::name)
            .toList();

    private final DSLContext dsl;

    public AudienceServiceRecordPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void deleteAllOf(long audienceAccountId, AudiencePersonalInformation destroyed) {
        dsl.deleteFrom(AUDIENCE_NOTIFICATION_INBOX).where(AUDIENCE_NOTIFICATION_INBOX.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(AUDIENCE_NOTIFICATION_PREFERENCE)
                .where(AUDIENCE_NOTIFICATION_PREFERENCE.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(AUDIENCE_EMAIL_VERIFICATION_TOKEN)
                .where(AUDIENCE_EMAIL_VERIFICATION_TOKEN.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(AUDIENCE_OAUTH_LINK).where(AUDIENCE_OAUTH_LINK.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(EVENT_OPEN_ALERT).where(EVENT_OPEN_ALERT.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(DAY_BEFORE_REMINDER).where(DAY_BEFORE_REMINDER.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(MARKETING_MAIL_WAITING).where(MARKETING_MAIL_WAITING.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(MARKETING_UNSUBSCRIBE_KEY).where(MARKETING_UNSUBSCRIBE_KEY.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(MARKETING_RECONFIRMATION).where(MARKETING_RECONFIRMATION.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)).execute();
        dsl.deleteFrom(NOTIFICATION_SEND_RECORD)
                .where(NOTIFICATION_SEND_RECORD.RECIPIENT_ADDRESS.in(destroyed.email().value(), destroyed.phoneNumber().digits()))
                .and(NOTIFICATION_SEND_RECORD.KIND.in(AUDIENCE_KINDS))
                .execute();
    }
}
