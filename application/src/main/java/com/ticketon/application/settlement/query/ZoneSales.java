package com.ticketon.application.settlement.query;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 회차와 구역마다의 총 판매액. 묶음권은 그날 몫으로 나누고, 나누고 남은 원 단위는 첫 회차에 더해 합이 총 판매액과 같다.
 *
 * @param sessionId 회차 id
 * @param date      회차의 날짜
 * @param startTime 시작 시각. 종일형이면 null
 * @param cancelled 취소된 회차인지
 * @param zoneId    구역 id
 * @param zoneName  구역 이름
 * @param tickets   티켓 수. 묶음권은 회차마다 센다
 * @param sales     판매액(원)
 */
public record ZoneSales(long sessionId, LocalDate date, LocalTime startTime, boolean cancelled, long zoneId, String zoneName, int tickets,
        long sales) {
}
