package com.ticketon.application.event.port.in;

import com.ticketon.application.event.query.RequestedOpenAlert;
import java.util.List;

/**
 * 관객의 오픈 알림 신청 목록.
 *
 * @param receiving 알림 설정의 예매 오픈 알림이 켜져 있는지
 */
public record OpenAlertsResult(List<RequestedOpenAlert> alerts, boolean receiving) {

    public OpenAlertsResult {
        alerts = List.copyOf(alerts);
    }
}
