package com.ticketon.application.eventchange.port.in;

/** 회차 연기 신청(docs/04 "회차 연기") — 운영진 누구나. 관리자가 승인해야 날짜가 바뀐다. */
public interface RequestPostponementUseCase {

    /**
     * 신청 화면 — 지금 일시와 옮겨질 표.
     *
     * @throws com.ticketon.domain.error.RuleViolationException 이미 취소했거나 시작한 회차면
     */
    PostponementFormResult form(EventSessionQuery query);

    /**
     * @return 신청 id
     * @throws com.ticketon.domain.error.RuleViolationException 이미 취소했거나 시작한 회차면, 새 일시가 지났거나 지금과 같거나 다른 회차와 겹치면, 그 회차의 신청이
     *                                                          이미 기다리면
     */
    long request(RequestPostponementCommand command);
}
