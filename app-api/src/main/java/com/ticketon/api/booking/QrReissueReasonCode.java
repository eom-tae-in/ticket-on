package com.ticketon.api.booking;

import com.ticketon.domain.ticket.QrReissueReasonKind;

/** QR 재발행 사유의 API 이름. 안쪽 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. */
public enum QrReissueReasonCode {

    /** 티켓이 외부에 유출됨. */
    LEAKED(QrReissueReasonKind.LEAKED),

    /** 계정이 도용된 것 같음. */
    ACCOUNT_STOLEN(QrReissueReasonKind.ACCOUNT_STOLEN),

    /** 기타 — 직접 입력한다. */
    OTHER(QrReissueReasonKind.OTHER);

    private final QrReissueReasonKind kind;

    QrReissueReasonCode(QrReissueReasonKind kind) {
        this.kind = kind;
    }

    QrReissueReasonKind toKind() {
        return kind;
    }
}
