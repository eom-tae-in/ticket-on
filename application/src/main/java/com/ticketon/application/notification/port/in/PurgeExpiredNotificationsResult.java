package com.ticketon.application.notification.port.in;

/**
 * 보관 기간이 지난 알림 기록 지우기 결과.
 *
 * @param inboxCount      지운 알림함 줄 수
 * @param sendRecordCount 지운 발송 이력 줄 수
 */
public record PurgeExpiredNotificationsResult(int inboxCount, int sendRecordCount) {
}
