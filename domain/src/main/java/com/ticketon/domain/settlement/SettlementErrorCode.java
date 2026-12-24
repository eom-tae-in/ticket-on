package com.ticketon.domain.settlement;

import com.ticketon.domain.error.ErrorCode;

/** 정산과 미수금에서 요청을 받아들일 수 없는 까닭(docs/11 "정산"). */
public enum SettlementErrorCode implements ErrorCode {

    /** 이미 정산을 마쳤다 — 두 관리자가 함께 눌렀을 때도 여기로 온다. */
    SETTLEMENT_ALREADY_COMPLETED("이미 정산을 완료한 행사입니다."),

    /** 불가항력 확인이 끝나지 않아 배상액이 정해지지 않았다(docs/04 "불가항력이면 배상이 없습니다"). */
    COMPENSATION_UNDECIDED("불가항력 확인이 끝나지 않은 취소가 있습니다. 배상 여부를 먼저 정해 주세요."),

    /** 영구 정지한 주최자다 — 정산 대기금은 보류한다(docs/01 "정지"). */
    SETTLEMENT_HELD("영구 정지된 주최자의 정산은 보류합니다."),

    /** 관리자가 본 뒤에 금액이나 계좌가 바뀌었다. */
    SETTLEMENT_CHANGED("그사이 정산액이나 받는 계좌가 바뀌었습니다. 새로 고친 뒤 다시 확인해 주세요."),

    /** 주최자의 정산 계좌가 없다. */
    SETTLEMENT_ACCOUNT_MISSING("이 주최자의 정산 계좌가 없습니다."),

    RECEIVABLE_NOT_FOUND("미수금을 찾을 수 없습니다."),

    /** 이미 납부를 확인했거나 다음 정산에서 뺐다. */
    RECEIVABLE_ALREADY_CLOSED("이미 납부를 확인했거나 다음 정산에서 뺀 미수금입니다."),

    /** 입금일이 미수금이 생기기 전이거나 오늘보다 뒤다. */
    RECEIVABLE_PAID_ON_OUT_OF_RANGE("입금일은 미수금이 생긴 날부터 오늘까지의 날짜로 입력해 주세요.");

    private final String message;

    SettlementErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
