package com.ticketon.api.event;

import com.ticketon.domain.event.ChangeNoticeDecision;

/** "예매자에게 알릴까요?" 답의 API 이름. */
public enum ChangeNoticeDecisionCode {

    /** [알리기] — 예매자에게 이메일과 문자를 보낸다. */
    NOTIFY(ChangeNoticeDecision.NOTIFY),

    /** [알리지 않음] */
    DO_NOT_NOTIFY(ChangeNoticeDecision.DO_NOT_NOTIFY);

    static final String DESCRIPTION = "예매자에게 알릴지 고른 답. 처음에는 보내지 않는다. 409 CHANGE_NOTICE_REQUIRED를 받으면 창에서 고른 답을 더해 "
            + "같은 요청을 다시 보낸다.";

    private final ChangeNoticeDecision decision;

    ChangeNoticeDecisionCode(ChangeNoticeDecision decision) {
        this.decision = decision;
    }

    /** 고르지 않았으면 null 그대로. */
    static ChangeNoticeDecision toDomain(ChangeNoticeDecisionCode code) {
        return code == null ? null : code.decision;
    }
}
