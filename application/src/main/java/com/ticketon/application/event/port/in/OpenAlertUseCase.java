package com.ticketon.application.event.port.in;

import com.ticketon.domain.account.AccountRef;

/** 예매 오픈 알림 신청 · 해제 · 목록(docs/06 "오픈 전에도 행사 페이지는 공개"). */
public interface OpenAlertUseCase {

    OpenAlertResult get(OpenAlertCommand command);

    /**
     * 신청한다. 이미 신청했으면 그대로 둔다.
     *
     * @throws com.ticketon.domain.error.RuleViolationException 예매 오픈을 기다리는 행사가 아니면
     */
    OpenAlertResult request(OpenAlertCommand command);

    /** 해제한다. 신청하지 않았으면 아무 일도 없다. 암호가 바뀌었거나 이미 열린 행사도 해제된다. */
    void cancel(OpenAlertCommand command);

    /** 아직 열리지 않은 행사의 신청 목록. 먼저 열리는 것부터. */
    OpenAlertsResult list(AccountRef account);
}
