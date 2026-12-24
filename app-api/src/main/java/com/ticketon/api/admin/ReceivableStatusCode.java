package com.ticketon.api.admin;

import com.ticketon.domain.settlement.ReceivableStatus;

/** 미수금 상태의 API 이름({@link ReceivableStatus}). */
public enum ReceivableStatusCode {

    /** 아직 받지 못했다. */
    OPEN,

    /** 다음 정산에서 뺐다. */
    DEDUCTED,

    /** 납부를 확인했다. */
    PAID;

    static ReceivableStatusCode from(ReceivableStatus status) {
        return switch (status) {
            case OPEN -> OPEN;
            case DEDUCTED -> DEDUCTED;
            case PAID -> PAID;
        };
    }
}
