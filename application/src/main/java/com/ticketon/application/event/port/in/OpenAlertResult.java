package com.ticketon.application.event.port.in;

/**
 * 한 행사의 오픈 알림 신청.
 *
 * @param requested 신청했는지
 * @param receiving 알림 설정의 예매 오픈 알림이 켜져 있는지. 꺼져 있으면 신청해도 메일과 문자가 가지 않는다
 */
public record OpenAlertResult(boolean requested, boolean receiving) {
}
