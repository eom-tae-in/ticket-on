package com.ticketon.domain.pricing;

import static com.ticketon.domain.pricing.BundleProductFixtures.DAY_MAY_3;
import static com.ticketon.domain.pricing.BundleProductFixtures.DAY_MAY_4;
import static com.ticketon.domain.pricing.BundleProductFixtures.DAY_MAY_5;
import static com.ticketon.domain.pricing.BundleProductFixtures.EXHIBITION_EVENT_ID;
import static com.ticketon.domain.pricing.BundleProductFixtures.EXHIBITION_ZONE;
import static com.ticketon.domain.pricing.BundleProductFixtures.FESTIVAL_EVENT_ID;
import static com.ticketon.domain.pricing.BundleProductFixtures.MAY_3;
import static com.ticketon.domain.pricing.BundleProductFixtures.MAY_4;
import static com.ticketon.domain.pricing.BundleProductFixtures.MAY_5;
import static com.ticketon.domain.pricing.BundleProductFixtures.MAY_6;
import static com.ticketon.domain.pricing.BundleProductFixtures.NIGHT_MAY_4;
import static com.ticketon.domain.pricing.BundleProductFixtures.SESSION_MAY_3;
import static com.ticketon.domain.pricing.BundleProductFixtures.SESSION_MAY_4;
import static com.ticketon.domain.pricing.BundleProductFixtures.SESSION_MAY_5;
import static com.ticketon.domain.pricing.BundleProductFixtures.SESSION_MAY_6;
import static com.ticketon.domain.pricing.BundleProductFixtures.SESSION_MAY_7;
import static com.ticketon.domain.pricing.BundleProductFixtures.STANDING_A;
import static com.ticketon.domain.pricing.BundleProductFixtures.STANDING_B;
import static com.ticketon.domain.pricing.BundleProductFixtures.exhibitionFloorPlan;
import static com.ticketon.domain.pricing.BundleProductFixtures.exhibitionSchedule;
import static com.ticketon.domain.pricing.BundleProductFixtures.exhibitionScheduleWithDayMay4Cancelled;
import static com.ticketon.domain.pricing.BundleProductFixtures.exhibitionScheduleWithMay3Cancelled;
import static com.ticketon.domain.pricing.BundleProductFixtures.exhibitionThreeDayPass;
import static com.ticketon.domain.pricing.BundleProductFixtures.festivalFloorPlan;
import static com.ticketon.domain.pricing.BundleProductFixtures.festivalSchedule;
import static com.ticketon.domain.pricing.BundleProductFixtures.festivalThreeDayPass;
import static com.ticketon.domain.pricing.BundleProductFixtures.terms;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.event.ZoneBasePrice;
import com.ticketon.domain.event.ZoneCapacity;
import com.ticketon.domain.event.ZoneColor;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.event.ZoneName;
import com.ticketon.domain.policy.Percent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("묶음권 상품 가격 — 목록의 시작 가격과 회차를 고른 확정 가격 (docs/05 \"조합은 자동 생성하지 않습니다\")")
class BundleProductPriceTest {

    private static final Set<Long> ALL_FESTIVAL_SESSIONS = Set.of(SESSION_MAY_3, SESSION_MAY_4, SESSION_MAY_5, SESSION_MAY_6, SESSION_MAY_7);
    private static final Set<Long> ALL_EXHIBITION_SESSIONS = Set.of(DAY_MAY_3, DAY_MAY_4, NIGHT_MAY_4, DAY_MAY_5);

    private static BundleProduct festivalProduct(BundleProductTerms terms) {
        return BundleProduct.restore(11L, FESTIVAL_EVENT_ID, terms);
    }

    private static BundleProduct exhibitionPass() {
        return BundleProduct.restore(21L, EXHIBITION_EVENT_ID, exhibitionThreeDayPass());
    }

    private static void assertRuleViolation(ThrowingCallable callable, ErrorCode expected) {
        assertThatThrownBy(callable).isInstanceOfSatisfying(RuleViolationException.class,
                exception -> assertThat(exception.errorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("회차를 다 고르면 확정된다 — 관객이 고른 회차의 가격으로 계산")
    class ChosenSessions {

        @Test
        @DisplayName("5/3 (금) 40,000 + 5/4 (토) 50,000 + 5/5 (일) 50,000 = 140,000원 → 3일권 7% → 130,200원")
        void festivalPassPrice() {
            BundleProduct product = festivalProduct(festivalThreeDayPass());
            List<Long> chosen = List.of(SESSION_MAY_3, SESSION_MAY_4, SESSION_MAY_5);

            BundleDayPrices dayPrices = product.dayPricesFor(STANDING_A, chosen, festivalSchedule(), festivalFloorPlan());

            assertThat(dayPrices.prices()).extracting(SessionPrice::amount)
                    .containsExactly(Money.of(40_000), Money.of(50_000), Money.of(50_000));
            assertThat(dayPrices.total()).isEqualTo(Money.of(140_000));
            assertThat(product.priceFor(STANDING_A, chosen, festivalSchedule(), festivalFloorPlan())).isEqualTo(Money.of(130_200));
        }

        @Test
        @DisplayName("전시 3일권 — 5/4 낮을 고르면 그날 15,000원, 야간을 고르면 20,000원(회차별 조정 +5,000원)")
        void dayOrNightOnMay4() {
            BundleProduct product = exhibitionPass();

            BundleDayPrices day = product.dayPricesFor(EXHIBITION_ZONE, List.of(DAY_MAY_3, DAY_MAY_4, DAY_MAY_5),
                    exhibitionSchedule(), exhibitionFloorPlan());
            BundleDayPrices night = product.dayPricesFor(EXHIBITION_ZONE, List.of(DAY_MAY_3, NIGHT_MAY_4, DAY_MAY_5),
                    exhibitionSchedule(), exhibitionFloorPlan());

            assertThat(day.prices()).extracting(SessionPrice::amount).containsExactly(Money.of(15_000), Money.of(15_000), Money.of(15_000));
            assertThat(night.prices()).extracting(SessionPrice::amount).containsExactly(Money.of(15_000), Money.of(20_000), Money.of(15_000));
            assertThat(product.priceFor(EXHIBITION_ZONE, List.of(DAY_MAY_3, NIGHT_MAY_4, DAY_MAY_5), exhibitionSchedule(),
                    exhibitionFloorPlan())).isEqualTo(Money.of(46_500));
        }

        @Test
        @DisplayName("고른 차례와 상관없이 날짜 순서로 담는다 — 그날 몫을 날짜별 가격으로 나눌 수 있게")
        void orderedByDate() {
            BundleDayPrices dayPrices = exhibitionPass().dayPricesFor(EXHIBITION_ZONE, List.of(DAY_MAY_5, NIGHT_MAY_4, DAY_MAY_3),
                    exhibitionSchedule(), exhibitionFloorPlan());

            assertThat(dayPrices.prices()).extracting(SessionPrice::amount).containsExactly(Money.of(15_000), Money.of(20_000), Money.of(15_000));
        }

        @Test
        @DisplayName("이 묶음권을 팔지 않는 구역은 받지 않는다")
        void zoneNotIncluded() {
            assertRuleViolation(() -> festivalProduct(festivalThreeDayPass()).priceFor(STANDING_B,
                    List.of(SESSION_MAY_3, SESSION_MAY_4, SESSION_MAY_5), festivalSchedule(), festivalFloorPlan()),
                    PricingErrorCode.BUNDLE_ZONE_NOT_INCLUDED);
        }

        @Test
        @DisplayName("날짜마다 회차 하나씩이 아니면 받지 않는다 — 빠진 날짜, 한 날짜에 둘, 묶지 않은 날짜")
        void sessionsMustMatchDates() {
            BundleProduct festival = festivalProduct(festivalThreeDayPass());
            BundleProduct exhibition = exhibitionPass();

            assertRuleViolation(() -> festival.priceFor(STANDING_A, List.of(SESSION_MAY_3, SESSION_MAY_4), festivalSchedule(),
                    festivalFloorPlan()), PricingErrorCode.BUNDLE_SESSIONS_MISMATCH);
            assertRuleViolation(() -> festival.priceFor(STANDING_A, List.of(SESSION_MAY_3, SESSION_MAY_4, SESSION_MAY_6),
                    festivalSchedule(), festivalFloorPlan()), PricingErrorCode.BUNDLE_SESSIONS_MISMATCH);
            assertRuleViolation(() -> festival.priceFor(STANDING_A, List.of(SESSION_MAY_3, SESSION_MAY_4, SESSION_MAY_5, SESSION_MAY_6),
                    festivalSchedule(), festivalFloorPlan()), PricingErrorCode.BUNDLE_SESSIONS_MISMATCH);
            assertRuleViolation(() -> festival.priceFor(STANDING_A, List.of(SESSION_MAY_3, SESSION_MAY_3, SESSION_MAY_5),
                    festivalSchedule(), festivalFloorPlan()), PricingErrorCode.BUNDLE_SESSIONS_MISMATCH);
            assertRuleViolation(() -> exhibition.priceFor(EXHIBITION_ZONE, List.of(DAY_MAY_3, DAY_MAY_4, NIGHT_MAY_4),
                    exhibitionSchedule(), exhibitionFloorPlan()), PricingErrorCode.BUNDLE_SESSIONS_MISMATCH);
        }

        @Test
        @DisplayName("일정에 없는 회차는 찾을 수 없다")
        void unknownSession() {
            assertThatThrownBy(() -> festivalProduct(festivalThreeDayPass()).priceFor(STANDING_A, List.of(SESSION_MAY_3, SESSION_MAY_4, 999L),
                    festivalSchedule(), festivalFloorPlan()))
                    .isInstanceOfSatisfying(NotFoundException.class,
                            exception -> assertThat(exception.errorCode()).isEqualTo(EventErrorCode.SESSION_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("상품 목록의 시작 가격 — 가장 싼 회차 조합 기준 \"3일권 40,000원~\"")
    class StartingPrice {

        @Test
        @DisplayName("전시 3일권 7% — 날짜마다 가장 싼 회차 15,000 + 15,000 + 15,000 = 45,000원 → 41,800원~")
        void cheapestSessionPerDate() {
            assertThat(exhibitionPass().startingPrice(exhibitionSchedule(), exhibitionFloorPlan(), in(ALL_EXHIBITION_SESSIONS, EXHIBITION_ZONE)))
                    .contains(Money.of(41_800));
        }

        @Test
        @DisplayName("페스티벌 3일 통권 — 날짜당 회차 하나라 조합도 하나, 130,200원")
        void singleCombination() {
            assertThat(festivalProduct(festivalThreeDayPass()).startingPrice(festivalSchedule(), festivalFloorPlan(), in(ALL_FESTIVAL_SESSIONS, STANDING_A, STANDING_B)))
                    .contains(Money.of(130_200));
        }

        @Test
        @DisplayName("구역이 여럿이면 가장 싼 구역 — 스탠딩A 130,200원, 스탠딩B 30,000 + 40,000 + 40,000 = 110,000원 → 102,300원")
        void cheapestZone() {
            BundleProduct product = festivalProduct(terms(Set.of(MAY_3, MAY_4, MAY_5), Set.of(STANDING_A, STANDING_B), 7));

            assertThat(product.startingPrice(festivalSchedule(), festivalFloorPlan(), in(ALL_FESTIVAL_SESSIONS, STANDING_A, STANDING_B))).contains(Money.of(102_300));
        }

        @Test
        @DisplayName("예매할 수 있는 회차만 본다 — 5/4 낮의 예매가 마감되면 야간으로 46,500원~")
        void onlyBookableSessions() {
            Set<Long> withoutDayMay4 = Set.of(DAY_MAY_3, NIGHT_MAY_4, DAY_MAY_5);

            assertThat(exhibitionPass().startingPrice(exhibitionSchedule(), exhibitionFloorPlan(), in(withoutDayMay4, EXHIBITION_ZONE))).contains(Money.of(46_500));
        }

        @Test
        @DisplayName("매진된 회차 · 구역은 뺀다 — 5/4의 스탠딩B만 매진이면 스탠딩A로 130,200원~, 스탠딩A도 5/5가 매진이면 살 수 있는 조합이 없다")
        void soldOutZoneExcluded() {
            BundleProduct product = festivalProduct(terms(Set.of(MAY_3, MAY_4, MAY_5), Set.of(STANDING_A, STANDING_B), 7));
            Set<SessionZone> bookable = new HashSet<>(in(ALL_FESTIVAL_SESSIONS, STANDING_A, STANDING_B));
            bookable.remove(new SessionZone(SESSION_MAY_4, STANDING_B));

            assertThat(product.startingPrice(festivalSchedule(), festivalFloorPlan(), bookable)).contains(Money.of(130_200));

            bookable.remove(new SessionZone(SESSION_MAY_5, STANDING_A));

            assertThat(product.startingPrice(festivalSchedule(), festivalFloorPlan(), bookable)).isEmpty();
        }

        @Test
        @DisplayName("취소된 회차는 보지 않는다")
        void cancelledSessionIgnored() {
            assertThat(exhibitionPass().startingPrice(exhibitionScheduleWithDayMay4Cancelled(), exhibitionFloorPlan(), in(ALL_EXHIBITION_SESSIONS, EXHIBITION_ZONE)))
                    .contains(Money.of(46_500));
        }

        @Test
        @DisplayName("한 날짜라도 고를 회차가 없으면 살 수 있는 조합이 없다")
        void noSessionOnADate() {
            Set<Long> withoutMay3 = Set.of(DAY_MAY_4, NIGHT_MAY_4, DAY_MAY_5);

            assertThat(exhibitionPass().startingPrice(exhibitionSchedule(), exhibitionFloorPlan(), in(withoutMay3, EXHIBITION_ZONE))).isEmpty();
        }

        @Test
        @DisplayName("묶은 날짜가 지워져 일정에 없으면 살 수 있는 조합이 없다")
        void retiredDate() {
            BundleProduct product = festivalProduct(terms(Set.of(MAY_3, MAY_4, 599L), Set.of(STANDING_A), 7));

            assertThat(product.startingPrice(festivalSchedule(), festivalFloorPlan(), in(ALL_FESTIVAL_SESSIONS, STANDING_A, STANDING_B))).isEmpty();
        }

        @Test
        @DisplayName("묶은 구역이 도면에서 지워지면 그 구역만 뺀다 — 스탠딩B를 지우면 스탠딩A 130,200원, 둘 다 지우면 조합이 없다")
        void removedZone() {
            BundleProduct product = festivalProduct(terms(Set.of(MAY_3, MAY_4, MAY_5), Set.of(STANDING_A, STANDING_B), 7));
            FloorPlan withoutStandingB = festivalFloorPlan();
            withoutStandingB.removeZone(STANDING_B);

            assertThat(product.startingPrice(festivalSchedule(), withoutStandingB, in(ALL_FESTIVAL_SESSIONS, STANDING_A, STANDING_B))).contains(Money.of(130_200));

            withoutStandingB.removeZone(STANDING_A);

            assertThat(product.startingPrice(festivalSchedule(), withoutStandingB, in(ALL_FESTIVAL_SESSIONS, STANDING_A, STANDING_B))).isEmpty();
        }

        private static Set<SessionZone> in(Set<Long> sessionIds, long... zoneIds) {
            return sessionIds.stream()
                    .flatMap(sessionId -> Arrays.stream(zoneIds).mapToObj(zoneId -> new SessionZone(sessionId, zoneId)))
                    .collect(Collectors.toSet());
        }
    }

    @Nested
    @DisplayName("판매 멈춤 — 말없이 멈추지 않고 까닭을 준다 (docs/05 \"묶은 날짜나 파는 구역이 지워지면\")")
    class SalesHalt {

        @Test
        @DisplayName("팔 수 있으면 까닭이 없다 — 구역이 여럿이면 하나가 지워져도 남은 구역으로 판다")
        void sellable() {
            BundleProduct product = festivalProduct(terms(Set.of(MAY_3, MAY_4, MAY_5), Set.of(STANDING_A, STANDING_B), 7));
            FloorPlan withoutStandingB = festivalFloorPlan();
            withoutStandingB.removeZone(STANDING_B);

            assertThat(product.salesHalt(festivalSchedule(), festivalFloorPlan())).isEmpty();
            assertThat(product.salesHalt(festivalSchedule(), withoutStandingB)).isEmpty();
        }

        @Test
        @DisplayName("묶은 날짜가 지워지면 \"포함 날짜가 지워졌습니다\"")
        void dateRemoved() {
            BundleProduct product = festivalProduct(terms(Set.of(MAY_3, MAY_4, 599L), Set.of(STANDING_A), 7));

            assertThat(product.salesHalt(festivalSchedule(), festivalFloorPlan())).contains(BundleSalesHalt.INCLUDED_DATE_REMOVED);
            assertThat(BundleSalesHalt.INCLUDED_DATE_REMOVED.description()).isEqualTo("포함 날짜가 지워졌습니다");
        }

        @Test
        @DisplayName("하나뿐인 구역이 지워지면 \"파는 구역이 지워졌습니다\"")
        void zoneRemoved() {
            FloorPlan withoutStandingA = festivalFloorPlan();
            withoutStandingA.removeZone(STANDING_A);

            assertThat(festivalProduct(festivalThreeDayPass()).salesHalt(festivalSchedule(), withoutStandingA))
                    .contains(BundleSalesHalt.ZONE_REMOVED);
        }

        @Test
        @DisplayName("묶은 날짜의 회차가 하나라도 열리면 팔고, 모두 취소되면 멈춘다")
        void dateCancelled() {
            assertThat(exhibitionPass().salesHalt(exhibitionScheduleWithDayMay4Cancelled(), exhibitionFloorPlan())).isEmpty();
            assertThat(exhibitionPass().salesHalt(exhibitionScheduleWithMay3Cancelled(), exhibitionFloorPlan()))
                    .contains(BundleSalesHalt.INCLUDED_DATE_CANCELLED);
        }
    }

    @Nested
    @DisplayName("0원이 되는 할인율은 정할 때 막는다 — 가장 싼 회차 조합에 적용해도 1원 이상")
    class PositivePrice {

        private static final long CHEAP = 11L;

        @Test
        @DisplayName("기본가 50원 구역의 2일권(50 + 50 = 100원)에 20% → 80원 → 100원 내림 0원이라 받지 않는다")
        void zeroPriceRejected() {
            assertRuleViolation(() -> BundleProduct.create(FESTIVAL_EVENT_ID, terms(Set.of(MAY_3, MAY_6), Set.of(CHEAP), 20),
                    festivalSchedule(), floorPlanWithCheapZone(50)), PricingErrorCode.BUNDLE_PRICE_NOT_POSITIVE);
        }

        @Test
        @DisplayName("기본가 100원 구역의 2일권(200원)은 20% → 160원 → 100원이라 받는다")
        void positivePriceAllowed() {
            BundleProduct product = BundleProduct.create(FESTIVAL_EVENT_ID, terms(Set.of(MAY_3, MAY_6), Set.of(CHEAP), 20),
                    festivalSchedule(), floorPlanWithCheapZone(100));

            assertThat(product.terms().discountRate()).isEqualTo(Percent.of(20));
        }

        @Test
        @DisplayName("구역이 여럿이면 구역마다 본다 — 스탠딩A는 괜찮아도 50원 구역이 0원이면 받지 않는다")
        void everyZoneChecked() {
            assertRuleViolation(() -> BundleProduct.create(FESTIVAL_EVENT_ID, terms(Set.of(MAY_3, MAY_6), Set.of(STANDING_A, CHEAP), 20),
                    festivalSchedule(), floorPlanWithCheapZone(50)), PricingErrorCode.BUNDLE_PRICE_NOT_POSITIVE);
        }

        @Test
        @DisplayName("바꿀 때도 막는다")
        void reconfigureChecked() {
            BundleProduct product = festivalProduct(terms(Set.of(MAY_3, MAY_6), Set.of(CHEAP), 3));

            assertRuleViolation(() -> product.reconfigure(terms(Set.of(MAY_3, MAY_6), Set.of(CHEAP), 20), festivalSchedule(),
                    floorPlanWithCheapZone(50)), PricingErrorCode.BUNDLE_PRICE_NOT_POSITIVE);
            assertThat(product.terms().discountRate()).isEqualTo(Percent.of(3));
        }

        private static FloorPlan floorPlanWithCheapZone(long basePrice) {
            List<Zone> zones = new ArrayList<>(festivalFloorPlan().zones());
            zones.add(Zone.restore(CHEAP, ZoneKind.QUANTITY, ZoneName.of("체험"), ZoneColor.of("#30A46C"), ZoneBasePrice.of(basePrice),
                    ZoneCapacity.of(100)));
            return FloorPlan.restore(FESTIVAL_EVENT_ID, zones, List.of(), null);
        }
    }
}
