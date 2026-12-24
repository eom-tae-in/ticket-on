package com.ticketon.application.event.query;

import java.time.Instant;

/**
 * 관객이 오픈 알림을 신청한, 아직 열리지 않은 행사.
 *
 * @param bookingOpensAt 예매 오픈 시각. 주최자가 비웠으면 null
 */
public record RequestedOpenAlert(String publicAddress, String title, Instant bookingOpensAt) {
}
