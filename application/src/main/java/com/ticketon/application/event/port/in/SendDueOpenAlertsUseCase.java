package com.ticketon.application.event.port.in;

/** 예매가 열렸거나 없어진 행사의 신청자에게 알린다(docs/12 "예매 오픈 알림", "행사 삭제"). 정해진 시각에 도는 작업이 부른다. */
public interface SendDueOpenAlertsUseCase {

    /** @return 이번에 알린 신청 수 */
    int sendDue();
}
