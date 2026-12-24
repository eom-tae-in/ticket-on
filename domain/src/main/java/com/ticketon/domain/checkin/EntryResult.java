package com.ticketon.domain.checkin;

/** 스캔 결과 10종(docs/10 "결과 화면 — 무엇이 뜨나"). 스태프가 판단하지 않도록 모든 경우를 정해 둔다. */
public enum EntryResult {

    /** 정상 — 입장을 기록하고 통과시킨다. 재입장이 켜져 있으면 두 번째 스캔도 여기다. */
    ADMITTED(CheckinSignal.PASS),

    /** 이미 입장 — 막지 않고 경고한다. [그래도 입장 처리]로 들여보낼 수 있다. */
    ALREADY_ENTERED(CheckinSignal.WARNING),

    /** 다른 날짜 · 다른 회차. 끝난 회차도 여기다. */
    WRONG_SESSION(CheckinSignal.BLOCK),

    /** 입장 시간 전 — 오늘 회차인데 검표가 아직 열리지 않았다. */
    NOT_OPEN_YET(CheckinSignal.BLOCK),

    /** 취소되거나 회수된 티켓. */
    CANCELLED_TICKET(CheckinSignal.BLOCK),

    /** 취소된 회차 — 묶음권의 취소된 날. */
    CANCELLED_SESSION(CheckinSignal.BLOCK),

    /** 환불받은 날짜 — 묶음권에서 출연자 변경으로 포기한 날. */
    REFUNDED_DAY(CheckinSignal.BLOCK),

    /** 재발행 전 QR — 위조가 아니라 옛 캡처다. 들여보내지는 않는다. */
    REISSUED_QR(CheckinSignal.WARNING),

    /** 다른 행사의 QR. */
    WRONG_EVENT(CheckinSignal.BLOCK),

    /** 알 수 없는 QR. */
    UNKNOWN_QR(CheckinSignal.BLOCK);

    private final CheckinSignal signal;

    EntryResult(CheckinSignal signal) {
        this.signal = signal;
    }

    public CheckinSignal signal() {
        return signal;
    }
}
