package com.ticketon.application.booking.port.in;

import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.OperatingHours;
import com.ticketon.domain.event.SessionMode;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.inventory.RemainingSeatsBadge;
import com.ticketon.domain.organizer.BusinessInformation;
import com.ticketon.domain.policy.CancellationFeeTier;
import com.ticketon.domain.pricing.EarlyBirdUrgency;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 행사 상세.
 *
 * @param now                  서버의 지금 시각 — 오픈 카운트다운은 이 시각을 기준으로 센다(docs/06 "오픈 시각")
 * @param preview              미리보기 링크로 열었는지. 행사 상태와 상관없이 예매할 수 없다
 * @param status               지금 시각을 반영한 행사 상태
 * @param bookingOpensAt       예매 오픈 시각. 정하지 않았으면 null
 * @param pauseReason          주최자가 적은 판매 중단 사유. 없으면 null
 * @param endedOn              마지막 회차의 날짜. 행사가 끝나지 않았으면 null
 * @param minimumAge           이 나이 이상만. 0이면 제한 없음
 * @param defaultOperatingHours 종일형의 기본 운영 시간. 회차형이면 null
 * @param sessions             날짜와 시각 차례의 회차
 * @param zones                파는 구역. 끝났거나 취소된 행사는 고를 것이 없어 비어 있다
 * @param bundles              지금 파는 묶음권. 끝났거나 취소된 행사는 비어 있다
 * @param business             사업자 주최자의 판매자 정보. 비사업자면 null
 */
public record PublicEventResult(Instant now, boolean preview, EventStatus status, Instant bookingOpensAt, String pauseReason, LocalDate endedOn,
        String publicAddress, EventBasicInformation information, String posterUrl, int minimumAge, int maxSeatsPerSelection,
        SessionMode sessionMode, OperatingHours defaultOperatingHours, List<Session> sessions, List<ZonePrice> zones, List<Bundle> bundles,
        List<CancellationFeeTier> cancellationFeeTiers, long organizerId, String organizerName, boolean organizerClosed, int organizerPastEvents, BusinessInformation business) {

    public PublicEventResult {
        sessions = List.copyOf(sessions);
        zones = List.copyOf(zones);
        bundles = List.copyOf(bundles);
        cancellationFeeTiers = List.copyOf(cancellationFeeTiers);
    }

    /**
     * @param startTime      회차형의 시작. 종일형이면 null
     * @param endTime        회차형의 종료. 비워 두었거나 종일형이면 null
     * @param operatingHours 종일형의 그날 운영 시간. 회차형이면 null
     * @param performers     출연. 없으면 null
     * @param status         지금 시각의 회차 상태
     * @param remaining      모든 구역의 잔여를 더한 것. 예매를 열기 전이거나 끝난 회차면 null
     * @param badge          잔여 표시. 잔여가 null이면 표시 없음
     * @param zones          구역마다의 이 회차 가격과 잔여. 끝났거나 취소된 회차는 비어 있다
     */
    public record Session(long sessionId, LocalDate date, LocalTime startTime, LocalTime endTime, OperatingHours operatingHours, String performers,
            SessionStatus status, boolean cancelled, Integer remaining, RemainingSeatsBadge badge, List<SessionZone> zones) {

        public Session {
            zones = List.copyOf(zones);
        }
    }

    /**
     * @param regularPrice 회차 가격 조정을 반영한 정가
     * @param currentPrice 지금 조기예매를 반영한 가격
     * @param remaining    잔여. 예매를 열기 전이면 null
     */
    public record SessionZone(long zoneId, long regularPrice, long currentPrice, Integer remaining) {
    }

    /**
     * 구역마다의 가격 안내.
     *
     * @param lowestPrice      취소되지 않은 회차 가운데 가장 낮은 정가
     * @param highestPrice     가장 높은 정가
     * @param earlyBirdPrice   지금 조기예매로 살 수 있는 가장 낮은 가격. 조기예매가 없으면 null
     * @param earlyBirdUrgency 조기예매의 임박 단계 — 남은 몫의 숫자는 싣지 않는다(docs/05 "임박 표시"). 조기예매가 없으면 null
     */
    public record ZonePrice(long zoneId, ZoneKind kind, String name, String color, long lowestPrice, long highestPrice, Long earlyBirdPrice,
            EarlyBirdUrgency earlyBirdUrgency) {
    }

    /**
     * @param dates                 묶은 날짜 차례대로
     * @param zoneIds               이 묶음권을 파는 구역 — 도면 차례
     * @param discountRate          할인율(%)
     * @param startingPrice         지금 살 수 있는 가장 싼 조합의 정가. 살 수 있는 조합이 없으면 null
     */
    public record Bundle(long bundleProductId, String name, List<LocalDate> dates, List<Long> zoneIds, int discountRate, Long startingPrice) {

        public Bundle {
            dates = List.copyOf(dates);
            zoneIds = List.copyOf(zoneIds);
        }
    }
}
