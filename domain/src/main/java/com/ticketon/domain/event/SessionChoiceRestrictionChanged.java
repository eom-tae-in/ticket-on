package com.ticketon.domain.event;

import java.util.Objects;

/**
 * 회차 선택 제약이 바뀌었다는 알림 — 위저드 5단계를 저장한 뒤 유스케이스가 발행한다. 가격이 듣고, '행사 전체에서 한 회차만'으로 바꿨는데 묶음권이
 * 있으면 막는다(docs/06 "회차 선택 제약"). 막히면 그 저장이 함께 되돌려진다.
 *
 * @param eventId       행사 id
 * @param sessionChoice 바뀐 회차 선택 제약
 */
public record SessionChoiceRestrictionChanged(long eventId, SessionChoiceRestriction sessionChoice) {

    /**
     * @throws IllegalArgumentException id가 1보다 작으면
     */
    public SessionChoiceRestrictionChanged {
        if (eventId < 1) {
            throw new IllegalArgumentException("행사 id는 1 이상이어야 합니다: " + eventId);
        }
        Objects.requireNonNull(sessionChoice, "sessionChoice");
    }
}
