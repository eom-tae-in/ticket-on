package com.ticketon.application.event.port.out;

import com.ticketon.domain.event.EventPreviewToken;
import java.time.Instant;

/** 미리보기 링크 열쇠의 저장소 — 행사마다 하나다(docs/03 "미리보기 링크"). */
public interface EventPreviewTokenRepository {

    /**
     * 그 행사의 미리보기 열쇠를 돌려준다. 아직 없으면 넘긴 새 열쇠를 저장하고 그것을 돌려준다 — 두 운영진이 동시에 눌러도 같은 열쇠를 받는다.
     */
    EventPreviewToken findOrAdd(long eventId, EventPreviewToken newToken, Instant now);

    /** 그 행사의 미리보기 열쇠가 맞는지. */
    boolean matches(long eventId, EventPreviewToken token);
}
