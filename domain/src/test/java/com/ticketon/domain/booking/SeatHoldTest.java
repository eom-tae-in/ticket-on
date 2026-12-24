package com.ticketon.domain.booking;

import static com.ticketon.domain.booking.BookingFixtures.AUDIENCE_ID;
import static com.ticketon.domain.booking.BookingFixtures.DURING_SALES;
import static com.ticketon.domain.booking.BookingFixtures.FESTIVAL_EVENT_ID;
import static com.ticketon.domain.booking.BookingFixtures.MARCH_14_19H;
import static com.ticketon.domain.booking.BookingFixtures.MARCH_15_19H;
import static com.ticketon.domain.booking.BookingFixtures.PLAY_EVENT_ID;
import static com.ticketon.domain.booking.BookingFixtures.PLAY_ZONE_R;
import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_3;
import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_4;
import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_5;
import static com.ticketon.domain.booking.BookingFixtures.STANDING_A;
import static com.ticketon.domain.booking.BookingFixtures.THREE_DAY_PASS_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.error.DomainException;
import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.event.SeatsPerSelectionLimit;
import com.ticketon.domain.policy.Percent;
import com.ticketon.domain.pricing.Discount;
import com.ticketon.domain.pricing.DiscountPeriod;
import com.ticketon.domain.pricing.EarlyBird;
import com.ticketon.domain.pricing.EarlyBirdQuantity;
import com.ticketon.domain.pricing.EarlyBirdScope;
import com.ticketon.domain.pricing.EarlyBirdShare;
import com.ticketon.domain.pricing.EarlyBirdTerms;
import com.ticketon.domain.pricing.EarlyBirdUrgency;
import com.ticketon.domain.pricing.EarlyBirds;
import com.ticketon.domain.pricing.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 선점(docs/06 "좌석 선점", docs/05 "31번째 사람", docs/14 "선점"). 봄 정기공연 3/14 19:00의 R석 50,000원, 조기예매 30%(35,000원)를 3/10 12:00에 고른다.
 */
@DisplayName("선점")
class SeatHoldTest {

    private static final Instant NOW = DURING_SALES;
    private static final long HOLD_ID = 900L;
    private static final long EARLY_BIRD_ID = 10L;
    private static final long PLAY_ZONE_S = 5L;
    private static final Money REGULAR = Money.of(50_000);
    private static final Money DISCOUNTED = Money.of(35_000);
    private static final SeatsPerSelectionLimit FOUR = SeatsPerSelectionLimit.of(4);
    private static final EarlyBirds NO_EARLY_BIRDS = EarlyBirds.of(List.of());

    @Nested
    @DisplayName("타이머")
    class Timer {

        @Test
        @DisplayName("화면에 들어온 순간부터 10분 — 9분 59초는 유효하고 10분이면 만료다")
        void expiresAfterTenMinutes() {
            SeatHold hold = playHold();

            assertThat(hold.timeLeftAt(NOW)).isEqualTo(Duration.ofMinutes(10));
            hold.requireActiveAt(NOW.plusSeconds(599));
            assertThat(hold.isDueToExpireAt(NOW.plusSeconds(599))).isFalse();
            assertRejected(() -> hold.requireActiveAt(NOW.plusSeconds(600)), BookingErrorCode.SEAT_HOLD_EXPIRED);
            assertThat(hold.isDueToExpireAt(NOW.plusSeconds(600))).isTrue();
        }

        @Test
        @DisplayName("결제창을 열면 7분이 새로 돈다 — 6분 59초는 유효하고 7분이면 만료다. 정리 작업은 건드리지 않는다")
        void paymentRestartsWithSevenMinutes() {
            SeatHold hold = holdWithSeat(NO_EARLY_BIRDS);
            Instant opened = NOW.plus(Duration.ofMinutes(9));

            hold.openPayment(opened);

            hold.requireActiveAt(opened.plusSeconds(419));
            assertRejected(() -> hold.requireActiveAt(opened.plusSeconds(420)), BookingErrorCode.SEAT_HOLD_EXPIRED);
            assertThat(hold.isDueToExpireAt(opened.plusSeconds(420))).isFalse();
        }

        @Test
        @DisplayName("결제창을 연 채 7분이 끝나면 자리를 풀 수 있다 — 6분 59초에는 풀 수 없다")
        void abandonedPaymentReleasesSeats() {
            SeatHold hold = holdWithSeat(NO_EARLY_BIRDS);
            hold.openPayment(NOW);

            assertThat(hold.isPaymentOverdueAt(NOW.plusSeconds(419))).isFalse();
            assertThatIllegalStateException().isThrownBy(() -> hold.expireUnpaid(NOW.plusSeconds(419)));
            assertThat(hold.expireUnpaid(NOW.plusSeconds(420))).hasSize(1);
            assertRejected(() -> hold.requireActiveAt(NOW.plusSeconds(421)), BookingErrorCode.SEAT_HOLD_EXPIRED);
        }

        @Test
        @DisplayName("3분 남기고 결제창을 열었다가 실패하면 다시 3분이고, 좌석은 그대로다")
        void failedPaymentRestoresTimeLeft() {
            SeatHold hold = holdWithSeat(NO_EARLY_BIRDS);
            Instant opened = NOW.plus(Duration.ofMinutes(7));

            hold.openPayment(opened);
            Instant failed = opened.plus(Duration.ofMinutes(5));
            hold.failPayment(failed);

            assertThat(hold.timeLeftAt(failed)).isEqualTo(Duration.ofMinutes(3));
            assertThat(hold.tickets()).hasSize(1);
        }

        @Test
        @DisplayName("결제창을 닫았다가 다시 열어도 7분을 새로 시작하지 않는다")
        void reopeningPaymentKeepsDeadline() {
            SeatHold hold = holdWithSeat(NO_EARLY_BIRDS);
            hold.openPayment(NOW);

            hold.openPayment(NOW.plus(Duration.ofMinutes(5)));

            assertThat(hold.timeLeftAt(NOW.plus(Duration.ofMinutes(5)))).isEqualTo(Duration.ofMinutes(2));
        }
    }

    @Nested
    @DisplayName("1회 선택 매수")
    class SeatsPerSelection {

        @Test
        @DisplayName("4석까지 담고 5번째는 막는다. 이미 담은 좌석을 다시 눌러도 늘지 않는다")
        void fifthSeatIsRejected() {
            SeatHold hold = playHold();
            for (long seatId = 1; seatId <= 4; seatId++) {
                hold.addSeat(seatId, PLAY_ZONE_R, REGULAR, NO_EARLY_BIRDS, FOUR, NOW);
            }
            hold.addSeat(4, PLAY_ZONE_R, REGULAR, NO_EARLY_BIRDS, FOUR, NOW);

            assertThat(hold.tickets()).hasSize(4);
            assertRejected(() -> hold.addSeat(5, PLAY_ZONE_R, REGULAR, NO_EARLY_BIRDS, FOUR, NOW),
                    BookingErrorCode.SEATS_PER_SELECTION_EXCEEDED);
        }

        @Test
        @DisplayName("3일권 4장은 4매다 — 12매로 세지 않는다. 몫도 장마다 하나다")
        void bundleCountsTickets() {
            SeatHold hold = festivalPassHold();
            EarlyBirds earlyBirds = earlyBirds(30, 0);

            List<EarlyBirdShare> claimed = hold.chooseQuantity(STANDING_A, 4, Money.of(130_200), earlyBirds, FOUR, NOW);

            assertThat(hold.tickets()).hasSize(4);
            assertThat(claimed).extracting(EarlyBirdShare::count).containsExactly(4);
            assertRejected(() -> hold.chooseQuantity(STANDING_A, 5, Money.of(130_200), earlyBirds, FOUR, NOW),
                    BookingErrorCode.SEATS_PER_SELECTION_EXCEEDED);
        }

        @Test
        @DisplayName("좌석과 수량형 매수를 함께 담지 않는다")
        void seatsAndQuantityAreNotMixed() {
            SeatHold hold = holdWithSeat(NO_EARLY_BIRDS);

            assertRejected(() -> hold.chooseQuantity(STANDING_A, 1, REGULAR, NO_EARLY_BIRDS, FOUR, NOW),
                    BookingErrorCode.SEATS_AND_QUANTITY_NOT_MIXED);
        }
    }

    @Nested
    @DisplayName("조기예매 몫과 가격")
    class EarlyBirdShares {

        @Test
        @DisplayName("몫이 2장 남았는데 4매를 담으면 장마다 35,000 · 35,000 · 50,000 · 50,000원이고, 정가로 진행할지 묻는다")
        void mixedPrices() {
            SeatHold hold = SeatHold.start(PLAY_EVENT_ID, AUDIENCE_ID, BookingSelection.session(MARCH_14_19H), NOW);

            List<EarlyBirdShare> claimed = hold.chooseQuantity(STANDING_A, 4, REGULAR, earlyBirds(30, 28), FOUR, NOW);

            assertThat(claimed).extracting(EarlyBirdShare::count).containsExactly(2);
            assertThat(hold.tickets()).extracting(HeldTicket::price).containsExactly(DISCOUNTED, DISCOUNTED, REGULAR, REGULAR);
            assertThat(hold.totalPrice()).isEqualTo(Money.of(170_000));
            assertThat(hold.awaitsRegularPriceConfirmation()).isTrue();
            assertRejected(() -> hold.openPayment(NOW), BookingErrorCode.REGULAR_PRICE_NOT_CONFIRMED);
        }

        @Test
        @DisplayName("[계속]이면 정가로 확정되어 결제로 갈 수 있고, 같은 정가의 다음 좌석은 다시 묻지 않는다. 더 비싼 구역은 다시 묻는다")
        void confirmedPriceIsNotAskedAgain() {
            EarlyBirds soldOut = earlyBirds(30, 30);
            SeatHold hold = holdWithSeat(soldOut);
            assertThat(hold.awaitsRegularPriceConfirmation()).isTrue();

            assertThat(hold.confirmRegularPrice(NOW)).isTrue();
            hold.addSeat(2, PLAY_ZONE_R, REGULAR, soldOut, FOUR, NOW);
            assertThat(hold.awaitsRegularPriceConfirmation()).isFalse();

            hold.addSeat(3, PLAY_ZONE_S, Money.of(70_000), soldOut, FOUR, NOW);
            assertThat(hold.awaitsRegularPriceConfirmation()).isTrue();
        }

        @Test
        @DisplayName("[좌석 취소]면 묻던 좌석만 풀리고, 몫을 받은 좌석은 남는다")
        void cancelReleasesOnlyUnconfirmed() {
            EarlyBirds oneLeft = earlyBirds(30, 29);
            SeatHold hold = holdWithSeat(oneLeft);
            hold.addSeat(2, PLAY_ZONE_R, REGULAR, oneLeft, FOUR, NOW);

            List<HeldTicket> released = hold.cancelUnconfirmed(NOW);

            assertThat(released).singleElement().satisfies(ticket -> assertThat(ticket.seatId()).hasValue(2));
            assertThat(hold.tickets()).singleElement().satisfies(ticket -> assertThat(ticket.price()).isEqualTo(DISCOUNTED));
        }

        @Test
        @DisplayName("닿는 조기예매가 없으면 정가이고 묻지 않는다")
        void noEarlyBirdIsNotAsked() {
            assertThat(holdWithSeat(NO_EARLY_BIRDS).awaitsRegularPriceConfirmation()).isFalse();
        }

        @Test
        @DisplayName("좌석을 눌렀다 놓기를 되풀이해도 몫은 하나만 쓴다 — 놓은 좌석의 몫을 다음 좌석이 이어받는다")
        void togglingDoesNotDrainShares() {
            EarlyBirds earlyBirds = earlyBirds(30, 0);
            SeatHold hold = playHold();
            for (long seatId = 1; seatId <= 30; seatId++) {
                hold.addSeat(seatId, PLAY_ZONE_R, REGULAR, earlyBirds, FOUR, NOW);
                assertThat(hold.removeSeat(seatId, earlyBirds, NOW)).isTrue();
            }

            assertThat(earlyBirds.all().getFirst().claimedCount()).isEqualTo(1);
            assertThat(hold.spareEarlyBirds()).hasSize(1);
        }

        @Test
        @DisplayName("몫을 받은 좌석을 놓으면 정가로 담긴 다른 좌석이 그 몫을 받는다")
        void remainingSeatTakesOverShare() {
            EarlyBirds oneLeft = earlyBirds(30, 29);
            SeatHold hold = holdWithSeat(oneLeft);
            hold.addSeat(2, PLAY_ZONE_R, REGULAR, oneLeft, FOUR, NOW);
            hold.confirmRegularPrice(NOW);

            hold.removeSeat(1, oneLeft, NOW);

            assertThat(hold.tickets()).singleElement().satisfies(ticket -> assertThat(ticket.price()).isEqualTo(DISCOUNTED));
            assertThat(hold.spareEarlyBirds()).isEmpty();
        }

        @Test
        @DisplayName("남은 몫은 그 조기예매가 닿지 않는 구역의 좌석에 붙지 않는다")
        void spareShareRespectsScope() {
            EarlyBirds exceptS = EarlyBirds.of(List.of(EarlyBird.restore(EARLY_BIRD_ID, PLAY_EVENT_ID,
                    terms(30, new EarlyBirdScope(Set.of(PLAY_ZONE_S), Set.of())), 0, EarlyBirdUrgency.NONE)));
            SeatHold hold = holdWithSeat(exceptS);
            hold.removeSeat(1, exceptS, NOW);

            hold.addSeat(3, PLAY_ZONE_S, Money.of(70_000), exceptS, FOUR, NOW);

            assertThat(hold.tickets()).singleElement().satisfies(ticket -> assertThat(ticket.earlyBird()).isEmpty());
            assertThat(hold.awaitsRegularPriceConfirmation()).isFalse();
        }

        @Test
        @DisplayName("매수를 줄이면 정가 티켓부터 놓고, 다시 늘리면 새로 잡는 만큼만 몫을 쓴다")
        void reducingQuantityDropsRegularFirst() {
            EarlyBirds twoLeft = earlyBirds(30, 28);
            SeatHold hold = SeatHold.start(PLAY_EVENT_ID, AUDIENCE_ID, BookingSelection.session(MARCH_14_19H), NOW);
            hold.chooseQuantity(STANDING_A, 4, REGULAR, twoLeft, FOUR, NOW);

            assertThat(hold.chooseQuantity(STANDING_A, 1, REGULAR, twoLeft, FOUR, NOW)).isEmpty();
            assertThat(hold.tickets()).extracting(HeldTicket::price).containsExactly(DISCOUNTED);

            assertThat(hold.chooseQuantity(STANDING_A, 2, REGULAR, twoLeft, FOUR, NOW)).isEmpty();
            assertThat(hold.tickets()).extracting(HeldTicket::price).containsExactly(DISCOUNTED, DISCOUNTED);
            assertThat(hold.chooseQuantity(STANDING_A, 0, REGULAR, twoLeft, FOUR, NOW)).isEmpty();
            assertThat(hold.tickets()).isEmpty();
        }
    }

    @Nested
    @DisplayName("끝남")
    class Ending {

        @Test
        @DisplayName("만료되면 담긴 자리를 돌려주고 조기예매 사용 수는 그대로다. 그 뒤의 요청은 만료 문구로 막힌다")
        void expiryReleasesSeatsButNotShares() {
            EarlyBirds earlyBirds = earlyBirds(30, 0);
            SeatHold hold = holdWithSeat(earlyBirds);
            Instant expired = NOW.plus(Duration.ofMinutes(10));

            assertThat(hold.expire(expired)).hasSize(1);

            assertThat(hold.status()).isEqualTo(SeatHoldStatus.EXPIRED);
            assertThat(hold.tickets()).isEmpty();
            assertThat(earlyBirds.all().getFirst().claimedCount()).isEqualTo(1);
            assertRejected(() -> hold.addSeat(2, PLAY_ZONE_R, REGULAR, earlyBirds, FOUR, expired), BookingErrorCode.SEAT_HOLD_EXPIRED);
        }

        @Test
        @DisplayName("같은 회차로 다시 들어오면 같은 선점이고, 다른 회차를 고르면 앞의 것이 풀린다")
        void replacedByAnotherSession() {
            SeatHold hold = holdWithSeat(NO_EARLY_BIRDS);
            assertThat(hold.isFor(BookingSelection.session(MARCH_14_19H), Optional.empty())).isTrue();
            assertThat(hold.isFor(BookingSelection.session(MARCH_15_19H), Optional.empty())).isFalse();

            assertThat(hold.replace()).hasSize(1);

            assertRejected(() -> hold.requireActiveAt(NOW), BookingErrorCode.SEAT_HOLD_REPLACED);
        }

        @Test
        @DisplayName("결제창을 연 뒤에는 좌석을 바꾸거나 다른 회차로 갈아탈 수 없다")
        void lockedDuringPayment() {
            SeatHold hold = holdWithSeat(NO_EARLY_BIRDS);
            hold.openPayment(NOW);

            assertRejected(() -> hold.removeSeat(1, NO_EARLY_BIRDS, NOW), BookingErrorCode.SEAT_HOLD_IN_PAYMENT);
            assertRejected(hold::replace, BookingErrorCode.SEAT_HOLD_IN_PAYMENT);
        }

        @Test
        @DisplayName("아무것도 고르지 않으면 결제로 갈 수 없다")
        void emptyHoldCannotPay() {
            assertRejected(() -> playHold().openPayment(NOW), BookingErrorCode.SEAT_HOLD_EMPTY);
        }
    }

    @Nested
    @DisplayName("변경하려고 잡은 선점")
    class ForChange {

        private static final TicketReplacement TWO_TICKETS = new TicketReplacement(77, List.of(501L, 502L));

        @Test
        @DisplayName("바꿀 장수까지만 담기고, 그만큼 골라야 결제로 간다")
        void asManyAsReplaced() {
            SeatHold hold = changeHold();
            hold.addSeat(1, PLAY_ZONE_R, REGULAR, NO_EARLY_BIRDS, FOUR, NOW);

            assertThat(hold.maxTickets(FOUR)).isEqualTo(2);
            assertRejected(() -> hold.openPayment(NOW), BookingErrorCode.CHANGE_TICKET_COUNT_DIFFERS);

            hold.addSeat(2, PLAY_ZONE_R, REGULAR, NO_EARLY_BIRDS, FOUR, NOW);
            assertRejected(() -> hold.addSeat(3, PLAY_ZONE_R, REGULAR, NO_EARLY_BIRDS, FOUR, NOW), BookingErrorCode.SEATS_PER_SELECTION_EXCEEDED);
            hold.openPayment(NOW);
        }

        @Test
        @DisplayName("같은 회차라도 새 예매나 다른 티켓의 변경과는 다른 선점이다")
        void notSharedWithNewBooking() {
            BookingSelection march14 = BookingSelection.session(MARCH_14_19H);

            assertThat(changeHold().isFor(march14, Optional.of(TWO_TICKETS))).isTrue();
            assertThat(changeHold().isFor(march14, Optional.empty())).isFalse();
            assertThat(changeHold().isFor(march14, Optional.of(new TicketReplacement(77, List.of(501L))))).isFalse();
        }

        private static SeatHold changeHold() {
            return SeatHold.startForChange(PLAY_EVENT_ID, AUDIENCE_ID, BookingSelection.session(MARCH_14_19H), TWO_TICKETS, NOW);
        }
    }

    private static SeatHold playHold() {
        return SeatHold.start(PLAY_EVENT_ID, AUDIENCE_ID, BookingSelection.session(MARCH_14_19H), NOW);
    }

    private static SeatHold holdWithSeat(EarlyBirds earlyBirds) {
        SeatHold hold = playHold();
        hold.addSeat(1, PLAY_ZONE_R, REGULAR, earlyBirds, FOUR, NOW);
        return hold;
    }

    private static SeatHold festivalPassHold() {
        return SeatHold.restore(HOLD_ID, FESTIVAL_EVENT_ID, AUDIENCE_ID, List.of(SESSION_MAY_3, SESSION_MAY_4, SESSION_MAY_5), THREE_DAY_PASS_ID,
                SeatHoldStatus.ACTIVE, SeatHoldTimer.start(NOW), List.of(), List.of(), null);
    }

    private static EarlyBirds earlyBirds(int quantity, int claimed) {
        return EarlyBirds.of(List.of(EarlyBird.restore(EARLY_BIRD_ID, PLAY_EVENT_ID, terms(quantity, EarlyBirdScope.everything()), claimed,
                EarlyBirdUrgency.NONE)));
    }

    private static EarlyBirdTerms terms(int quantity, EarlyBirdScope scope) {
        DiscountPeriod period = DiscountPeriod.of(NOW.minus(Duration.ofDays(9)), NOW.plus(Duration.ofDays(1)));
        return EarlyBirdTerms.limited(Discount.rate(Percent.of(30)), period, EarlyBirdQuantity.of(quantity), scope);
    }

    private static void assertRejected(ThrowingCallable action, ErrorCode errorCode) {
        assertThatThrownBy(action).isInstanceOfSatisfying(DomainException.class,
                exception -> assertThat(exception.errorCode()).isEqualTo(errorCode));
    }
}
