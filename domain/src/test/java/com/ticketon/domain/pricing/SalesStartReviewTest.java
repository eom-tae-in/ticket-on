package com.ticketon.domain.pricing;

import static com.ticketon.domain.pricing.BundleProductFixtures.FESTIVAL_EVENT_ID;
import static com.ticketon.domain.pricing.BundleProductFixtures.MAY_3;
import static com.ticketon.domain.pricing.BundleProductFixtures.STANDING_A;
import static com.ticketon.domain.pricing.BundleProductFixtures.TABLE_SEATS;
import static com.ticketon.domain.pricing.BundleProductFixtures.festivalSchedule;
import static com.ticketon.domain.pricing.BundleProductFixtures.festivalThreeDayPass;
import static com.ticketon.domain.pricing.BundleProductFixtures.terms;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.ImageFormat;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.BlockAngle;
import com.ticketon.domain.event.BlockName;
import com.ticketon.domain.event.BlockSize;
import com.ticketon.domain.event.BookingSettings;
import com.ticketon.domain.event.CanvasPoint;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.EventCategoryCatalog;
import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventTitle;
import com.ticketon.domain.event.EventType;
import com.ticketon.domain.event.EventWizardStep;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatAttribute;
import com.ticketon.domain.event.SeatBlock;
import com.ticketon.domain.event.SeatNumber;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.event.Zone;
import com.ticketon.domain.event.ZoneBasePrice;
import com.ticketon.domain.event.ZoneCapacity;
import com.ticketon.domain.event.ZoneColor;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.event.ZoneName;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 늦여름(docs/15 이도현)의 페스티벌 — 종일형 12:00~22:00, 5/3 ~ 5/7. 마지막 날의 예매 종료는 5/7 마지막 입장의 1시간 전이다. */
@DisplayName("판매 시작 직전 검증 (docs/03 \"행사 만들기 위저드\")")
class SalesStartReviewTest {

    private static final Instant APRIL_1 = korean(4, 1);

    @Test
    @DisplayName("포스터 · 회차 · 구역을 갖추면 빠진 것이 없다")
    void complete() {
        assertThat(gaps(withPoster(), Optional.of(festivalSchedule()), standing(40_000), APRIL_1)).isEmpty();
    }

    @Test
    @DisplayName("1단계만 저장한 행사는 포스터(1단계) · 회차(2단계) · 구역(3단계)이 빠졌다고 한꺼번에 알려 준다")
    void everythingMissing() {
        assertThat(gaps(withoutPoster(), Optional.empty(), FloorPlan.empty(FESTIVAL_EVENT_ID), APRIL_1))
                .extracting(gap -> gap.requirement().step())
                .containsExactly(EventWizardStep.BASIC_INFORMATION, EventWizardStep.SCHEDULE, EventWizardStep.SEATING);
    }

    @Test
    @DisplayName("회차 방식만 고르고 회차가 없으면 2단계로 보낸다")
    void noSession() {
        assertOnly(gaps(withPoster(), Optional.of(EventSchedule.timed(FESTIVAL_EVENT_ID)), standing(40_000), APRIL_1),
                SalesStartRequirement.SESSION);
    }

    @Test
    @DisplayName("모든 회차의 예매 시간이 지났으면 2단계로 보내고, 하루라도 남았으면 시작할 수 있다")
    void pastSessions() {
        assertThat(gaps(withPoster(), Optional.of(festivalSchedule()), standing(40_000), korean(5, 7))).isEmpty();
        assertOnly(gaps(withPoster(), Optional.of(festivalSchedule()), standing(40_000), korean(5, 8)),
                SalesStartRequirement.BOOKABLE_SESSION);
    }

    @Test
    @DisplayName("좌석이 없거나 모두 쓰지 않는 좌석인 지정형 구역은 이름과 함께 3단계로 보낸다")
    void zoneWithoutSeats() {
        assertOnly(gaps(withPoster(), Optional.of(festivalSchedule()), tableSeats(List.of()), APRIL_1),
                SalesStartRequirement.SEAT_IN_ZONE, "테이블석");
        assertOnly(gaps(withPoster(), Optional.of(festivalSchedule()), tableSeats(List.of(false)), APRIL_1),
                SalesStartRequirement.SEAT_IN_ZONE, "테이블석");
        assertThat(gaps(withPoster(), Optional.of(festivalSchedule()), tableSeats(List.of(false, true)), APRIL_1)).isEmpty();
    }

    @Test
    @DisplayName("묶은 날짜가 지워진 묶음권은 이름과 함께 4단계로 보내고, 팔 수 있는 묶음권은 걸리지 않는다")
    void haltedBundle() {
        BundleProduct sellable = BundleProduct.restore(71, FESTIVAL_EVENT_ID, festivalThreeDayPass());
        BundleProduct halted = BundleProduct.restore(72, FESTIVAL_EVENT_ID, terms(Set.of(MAY_3, 999L), Set.of(STANDING_A), 3));

        assertOnly(SalesStartReview.gapsOf(withPoster(), Optional.of(festivalSchedule()), standing(40_000),
                List.of(sellable, halted), APRIL_1), SalesStartRequirement.SELLABLE_BUNDLE_PRODUCT, "묶음권");
    }

    @Test
    @DisplayName("오픈 시각이 마지막 회차의 예매 종료와 같거나 늦으면 5단계로 보낸다")
    void opensAfterClose() {
        Instant salesEndsAt = festivalSchedule().salesEndsAt(BookingSettings.defaults()).orElseThrow();

        assertOnly(gaps(openingAt(salesEndsAt), Optional.of(festivalSchedule()), standing(40_000), APRIL_1),
                SalesStartRequirement.OPEN_BEFORE_CLOSE);
        assertThat(gaps(openingAt(salesEndsAt.minusSeconds(60)), Optional.of(festivalSchedule()), standing(40_000), APRIL_1)).isEmpty();
    }

    private static List<SalesStartGap> gaps(Event event, Optional<EventSchedule> schedule, FloorPlan floorPlan, Instant now) {
        return SalesStartReview.gapsOf(event, schedule, floorPlan, List.of(), now);
    }

    private static void assertOnly(List<SalesStartGap> gaps, SalesStartRequirement requirement, String... names) {
        assertThat(gaps).containsExactly(new SalesStartGap(requirement, List.of(names)));
    }

    private static Event withoutPoster() {
        return Event.create(3, new EventPublicAddress("a".repeat(32)), new EventBasicInformation(EventTitle.of("늦여름 페스티벌"),
                EventType.FESTIVAL, EventCategoryCatalog.initial().select(EventType.FESTIVAL, "음악", null), "사흘 동안의 음악.",
                new Venue("한강 잔디마당", "서울특별시 영등포구 여의동로 330"), null, null, null), korean(3, 1));
    }

    private static Event withPoster() {
        Event event = withoutPoster();
        event.changePoster(EventPoster.issue("p".repeat(32), ImageFormat.JPEG), korean(3, 1));
        return event;
    }

    private static Event openingAt(Instant opensAt) {
        Event event = withPoster();
        BookingSettings defaults = BookingSettings.defaults();
        event.changeBookingSettings(new BookingSettings(opensAt, defaults.bookingCloseLeadTime(), defaults.checkinOpenLeadTime(),
                defaults.seatsPerSelection(), defaults.ticketsPerPerson(), defaults.sessionChoice(), defaults.reentry(),
                defaults.ageRestriction()));
        return event;
    }

    private static FloorPlan standing(long basePrice) {
        return FloorPlan.restore(FESTIVAL_EVENT_ID, List.of(Zone.restore(STANDING_A, ZoneKind.QUANTITY, ZoneName.of("스탠딩A"),
                ZoneColor.of("#3366FF"), ZoneBasePrice.of(basePrice), ZoneCapacity.of(500))), List.of(), null);
    }

    /** 테이블석 구역과, 거기 배정한 좌석 — 좌석마다 쓰는지. */
    private static FloorPlan tableSeats(List<Boolean> seatsActive) {
        Zone zone = Zone.restore(TABLE_SEATS, ZoneKind.DESIGNATED, ZoneName.of("테이블석"), ZoneColor.of("#FFAA00"),
                ZoneBasePrice.of(60_000), null);
        List<Seat> seats = new ArrayList<>();
        for (int index = 0; index < 2; index++) {
            boolean assigned = index < seatsActive.size();
            seats.add(Seat.restore(index + 1, SeatNumber.of(1, index + 1), assigned ? TABLE_SEATS : null, SeatAttribute.GENERAL,
                    !assigned || seatsActive.get(index)));
        }
        return FloorPlan.restore(FESTIVAL_EVENT_ID, List.of(zone), List.of(SeatBlock.restore(1, BlockName.of("테이블"), BlockSize.of(1, 2),
                CanvasPoint.ORIGIN, BlockAngle.NONE, seats)), null);
    }

    private static Instant korean(int month, int day) {
        return KoreanTime.toInstant(LocalDateTime.of(2026, month, day, 0, 0));
    }
}
