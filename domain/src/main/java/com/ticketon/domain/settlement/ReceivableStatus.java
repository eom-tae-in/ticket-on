package com.ticketon.domain.settlement;

/** 미수금의 상태(docs/11 "정산액이 마이너스인 경우"). */
public enum ReceivableStatus {

    /** 아직 받지 못했다. 이 상태의 미수금이 있으면 주최자를 닫을 수 없다. */
    OPEN,

    /** 다음 행사의 정산에서 뺐다. */
    DEDUCTED,

    /** 주최자가 직접 냈고 관리자가 확인했다. */
    PAID
}
