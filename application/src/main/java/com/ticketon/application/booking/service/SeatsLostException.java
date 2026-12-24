package com.ticketon.application.booking.service;

/** 승인은 났는데 잡아 둔 자리를 팔 수 없다. 일어나지 않아야 하는 일이고, 그래도 일어나면 전액 환불한다(docs/06 "자동 환불 + 사과 안내"). */
class SeatsLostException extends RuntimeException {

    SeatsLostException(String detail) {
        super("승인된 결제의 자리를 확정할 수 없습니다: " + detail);
    }
}
