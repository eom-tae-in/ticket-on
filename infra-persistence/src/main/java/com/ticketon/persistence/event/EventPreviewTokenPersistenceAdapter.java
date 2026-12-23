package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT_PREVIEW_TOKEN;

import com.ticketon.application.event.port.out.EventPreviewTokenRepository;
import com.ticketon.domain.event.EventPreviewToken;
import java.time.Instant;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 미리보기 열쇠 저장소(event_preview_token — V33) 어댑터. 넣기가 겹치면 먼저 들어간 줄을 남기고, 넣은 뒤 다시 읽어 저장된 열쇠를 돌려준다. */
@Component
public class EventPreviewTokenPersistenceAdapter implements EventPreviewTokenRepository {

    private final DSLContext dsl;

    public EventPreviewTokenPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public EventPreviewToken findOrAdd(long eventId, EventPreviewToken newToken, Instant now) {
        dsl.insertInto(EVENT_PREVIEW_TOKEN)
                .set(EVENT_PREVIEW_TOKEN.EVENT_ID, eventId)
                .set(EVENT_PREVIEW_TOKEN.TOKEN, newToken.value())
                .set(EVENT_PREVIEW_TOKEN.ISSUED_AT, now.atOffset(ZoneOffset.UTC))
                .onConflict(EVENT_PREVIEW_TOKEN.EVENT_ID)
                .doNothing()
                .execute();
        return new EventPreviewToken(dsl.select(EVENT_PREVIEW_TOKEN.TOKEN)
                .from(EVENT_PREVIEW_TOKEN)
                .where(EVENT_PREVIEW_TOKEN.EVENT_ID.eq(eventId))
                .fetchSingle()
                .value1());
    }

    @Override
    public boolean matches(long eventId, EventPreviewToken token) {
        return dsl.fetchExists(EVENT_PREVIEW_TOKEN, EVENT_PREVIEW_TOKEN.EVENT_ID.eq(eventId).and(EVENT_PREVIEW_TOKEN.TOKEN.eq(token.value())));
    }
}
