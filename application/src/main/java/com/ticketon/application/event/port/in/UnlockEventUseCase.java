package com.ticketon.application.event.port.in;

import com.ticketon.domain.event.EventViewingPass;
import java.util.Optional;

/** 암호 보호 행사 열기(docs/03 "공개 수준 3단계"). */
public interface UnlockEventUseCase {

    /**
     * @return 세션에 간직할 열람 허용. 그사이 주최자가 암호 보호를 풀었으면 비어 있다
     * @throws com.ticketon.domain.error.RuleViolationException 암호가 틀리거나(EVENT_PASSWORD_MISMATCH), 이어서 여러 번 틀려 막혀 있으면
     *                                                        (EVENT_PASSWORD_TEMPORARILY_BLOCKED)
     * @throws com.ticketon.domain.error.NotFoundException      없거나 작성 중인 행사면(EVENT_NOT_FOUND)
     */
    Optional<EventViewingPass> unlock(UnlockEventCommand command);
}
