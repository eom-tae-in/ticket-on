package com.ticketon.application.notification.port.in;

/**
 * 보관 기간이 지난 알림 기록 지우기 — 들어오는 포트. 정해진 시각 작업이 매일 부른다(docs/11 "데이터 보관").
 * <p>
 * 관객 알림함은 받은 날부터 1년, 발송 이력은 90일이 지나면 지운다. 지울지는 서비스의 시계로 정한 한국 날짜로 판정하므로 하루 빠져도 다음에 밀린 것을
 * 지운다.
 */
public interface PurgeExpiredNotificationsUseCase {

    PurgeExpiredNotificationsResult purgeExpiredNotifications();
}
