package com.ticketon.persistence.admin;

import static com.ticketon.persistence.jooq.Tables.AUDIENCE_OAUTH_LINK;
import static com.ticketon.persistence.jooq.Tables.EVENT_REPORT;

import com.ticketon.application.admin.port.out.AudienceFactsQueryPort;
import com.ticketon.application.admin.query.AudienceFacts;
import com.ticketon.domain.account.OAuthProvider;
import java.time.Instant;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 사용자 찾기({@link AudienceFactsQueryPort}). */
@Component
class AudienceFactsQueryPersistenceAdapter implements AudienceFactsQueryPort {

    private final DSLContext dsl;

    AudienceFactsQueryPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public AudienceFacts read(long audienceAccountId, Instant reportsSince) {
        return new AudienceFacts(
                dsl.select(AUDIENCE_OAUTH_LINK.PROVIDER)
                        .from(AUDIENCE_OAUTH_LINK)
                        .where(AUDIENCE_OAUTH_LINK.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId))
                        .orderBy(AUDIENCE_OAUTH_LINK.LINKED_AT)
                        .fetch(row -> OAuthProvider.valueOf(row.value1())),
                dsl.fetchCount(EVENT_REPORT, EVENT_REPORT.AUDIENCE_ACCOUNT_ID.eq(audienceAccountId)
                        .and(EVENT_REPORT.RECEIVED_AT.ge(reportsSince.atOffset(ZoneOffset.UTC)))));
    }
}
