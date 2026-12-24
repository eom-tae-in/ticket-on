package com.ticketon.application.stats.port.in;

import com.ticketon.application.pricing.port.in.DiscountResult;
import com.ticketon.domain.booking.BookerAgeGroup;
import com.ticketon.domain.pricing.EarlyBirdStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * 예매 현황. 결제 대기 건은 세지 않고, 판매와 초대를 나눈다. 이름과 전화번호는 없다.
 *
 * @param total     취소된 회차를 뺀 행사 전체
 * @param sessions  취소된 회차까지, 시작하는 차례
 * @param ageGroups 행사 전체의 연령대. 예매자가 30명 미만이면 null
 * @param now       몇 시 기준인지
 */
public record BookingStatusResult(Total total, List<Session> sessions, List<EarlyBirdUse> earlyBirds, List<CouponUse> coupons,
        AgeGroups ageGroups, Integer openAlertRequests, Instant now) {

    public BookingStatusResult {
        sessions = List.copyOf(sessions);
        earlyBirds = List.copyOf(earlyBirds);
        coupons = List.copyOf(coupons);
    }

    /**
     * 자리 수. 묶음권 한 장은 묶은 회차마다 한 자리다.
     *
     * @param sold     예매로 나간 자리
     * @param sellable 관객에게 파는 자리 — 판매 제외석과 관계자석, 초대한 자리를 뺀다
     * @param invited  초대권
     * @param withheld 관객에게 팔지 않는 자리 — 초대한 자리도 든다
     */
    public record Seats(int sold, int sellable, int remaining, int invited, int withheld) {

        public Seats plus(Seats other) {
            return new Seats(sold + other.sold, sellable + other.sellable, remaining + other.remaining, invited + other.invited,
                    withheld + other.withheld);
        }
    }

    /**
     * 행사 전체.
     *
     * @param soldToday 오늘(한국 날짜) 결제한 예매의 자리. 그 뒤 취소한 자리는 뺀다
     * @param netSales  순매출(원) — 판매 − 환불
     * @param refunded  환불액(원)
     */
    public record Total(Seats seats, int soldToday, List<Zone> zones, long netSales, long refunded) {

        public Total {
            zones = List.copyOf(zones);
        }
    }

    /**
     * 회차 하나.
     *
     * @param startTime      종일형이면 null
     * @param dayNumber      행사의 며칠째인지
     * @param performers     출연. 적지 않았으면 null
     * @param entered        입장한 티켓 — 초대권도 든다
     * @param ticketsToEnter 들어올 수 있던 티켓 — 초대권도 든다. 아직 검표를 열지 않은 회차는 0
     * @param ageGroups      이 회차 예매자의 연령대. 30명 미만이면 null
     */
    public record Session(long sessionId, LocalDate date, LocalTime startTime, int dayNumber, String performers, SessionSalesState state,
            Seats seats, List<Zone> zones, int entered, int ticketsToEnter, AgeGroups ageGroups) {

        public Session {
            zones = List.copyOf(zones);
        }
    }

    public record Zone(long zoneId, String name, String color, Seats seats) {
    }

    /** @param quantity 수량. 기간만 있는 조기예매면 null */
    public record EarlyBirdUse(long earlyBirdId, DiscountResult discount, Instant startsAt, Instant endsAt, EarlyBirdStatus status,
            Integer quantity, int claimed) {
    }

    public record CouponUse(long couponId, String code, DiscountResult discount, int usageLimit, int used) {
    }

    /**
     * 예매자 연령대. 연령대마다의 인원수는 담지 않는다.
     *
     * @param bookers  예매자 수 — 비율의 분모
     * @param percents 연령대마다의 비율(%). 없는 연령대는 0
     */
    public record AgeGroups(int bookers, Map<BookerAgeGroup, Integer> percents) {

        public AgeGroups {
            percents = Map.copyOf(percents);
        }
    }
}
