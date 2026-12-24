package com.ticketon.domain.booking;

import static com.ticketon.domain.booking.BookingFixtures.MARCH_14_19H;
import static com.ticketon.domain.booking.BookingFixtures.MARCH_22_19H;
import static com.ticketon.domain.booking.BookingFixtures.bookedTicket;
import static com.ticketon.domain.booking.BookingFixtures.cancelledBookedTicket;
import static com.ticketon.domain.booking.BookingFixtures.defaultSettings;
import static com.ticketon.domain.booking.BookingFixtures.eightPerformances;
import static com.ticketon.domain.booking.BookingFixtures.festivalPassTicket;
import static com.ticketon.domain.booking.BookingFixtures.festivalSchedule;
import static com.ticketon.domain.booking.BookingFixtures.korean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.policy.Percent;
import com.ticketon.domain.pricing.Discount;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketBeforeDiscount;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("예매 변경 계산 — 기존 티켓 환불 + 새 티켓 전액 결제 (docs/08 \"예매 변경\")")
class BookingChangeCalculatorTest {

    private static final Instant LONG_AGO = korean(2026, 3, 1, 14, 0);

    /** 3/14 19:00 공연의 2일 전 — 공제 30%. */
    private static final Instant TWO_DAYS_BEFORE = korean(2026, 3, 12, 10, 0);

    private final BookingChangeCalculator calculator =
            new BookingChangeCalculator(defaultSettings(), CancellationPolicy.standard(), eightPerformances());

    @Nested
    @DisplayName("문서의 예시")
    class DocumentExamples {

        @Test
        @DisplayName("S석 50,000원 → 2일 전 A석 30,000원: 환불 35,000 · 결제 30,000 → 5,000원이 관객에게")
        void downgrade() {
            BookingChange change = change(bookedTicket(MARCH_14_19H), 30_000);

            assertThat(change.refundAmount()).isEqualTo(Money.of(35_000));
            assertThat(change.paymentAmount()).isEqualTo(Money.of(30_000));
            assertThat(change.returnedToAudience()).isEqualTo(Money.of(5_000));
            assertThat(change.additionalPayment()).isEqualTo(Money.ZERO);
        }

        @Test
        @DisplayName("S석 50,000원 → VIP 80,000원: 45,000원 추가 결제")
        void upgrade() {
            BookingChange change = change(bookedTicket(MARCH_14_19H), 80_000);

            assertThat(change.additionalPayment()).isEqualTo(Money.of(45_000));
            assertThat(change.returnedToAudience()).isEqualTo(Money.ZERO);
        }

        @Test
        @DisplayName("연기로 면제된 S석 50,000원 → VIP 80,000원: 환불 50,000 → 30,000원 추가 결제")
        void exempt() {
            Ticket ticket = bookedTicket(MARCH_14_19H);
            ticket.exemptFromDeduction(DeductionExemptionCause.POSTPONEMENT);

            BookingChange change = change(ticket, 80_000);

            assertThat(change.refundAmount()).isEqualTo(Money.of(50_000));
            assertThat(change.additionalPayment()).isEqualTo(Money.of(30_000));
        }

        @Test
        @DisplayName("먼 회차를 가까운 회차로 바꿔도 기존 회차 기준이다 — 3/22 공연, 오늘 3/12 → 10일 전 0%")
        void existingSessionDecides() {
            TicketRefund refund = change(bookedTicket(MARCH_22_19H), 50_000).tickets().getFirst().refund();

            assertThat(refund.viewingDate()).isEqualTo(LocalDate.of(2026, 3, 22));
            assertThat(refund.daysBefore()).isEqualTo(10);
            assertThat(refund.deductionRate()).isEqualTo(Percent.of(0));
        }
    }

    @Test
    @DisplayName("출연자가 바뀐 표를 변경하면 공제는 없고 배상도 없다")
    void noCompensation() {
        Ticket ticket = bookedTicket(MARCH_14_19H);
        ticket.exemptFromDeduction(DeductionExemptionCause.PERFORMER_CHANGE);

        TicketRefund refund = change(ticket, 50_000).tickets().getFirst().refund();

        assertThat(refund.refundAmount()).isEqualTo(Money.of(50_000));
        assertThat(refund.compensation()).isEqualTo(Money.ZERO);
    }

    @Nested
    @DisplayName("쿠폰은 따라간다")
    class Coupon {

        private final Discount twentyPercent = Discount.rate(Percent.of(20));
        private final Discount fiveThousand = Discount.fixedAmount(Money.of(5_000));

        @Test
        @DisplayName("정률 20%는 새 가격에 같은 비율 — 80,000원 → 64,000원")
        void rate() {
            TicketPrice price = newPrice(couponTicket(10_000), TicketBeforeDiscount.regular(Money.of(80_000)), twentyPercent);

            assertThat(price.price()).isEqualTo(Money.of(64_000));
            assertThat(price.discountKind()).isEqualTo(DiscountKind.COUPON);
        }

        @Test
        @DisplayName("정액은 기존 티켓에 나눠 둔 1,250원 그대로")
        void fixedShare() {
            TicketPrice price = newPrice(couponTicket(1_250), TicketBeforeDiscount.regular(Money.of(80_000)), fiveThousand);

            assertThat(price.price()).isEqualTo(Money.of(78_750));
        }

        @Test
        @DisplayName("정액이 새 가격보다 커도 결제할 수 있는 100원은 남긴다")
        void fixedOverPrice() {
            TicketPrice price = newPrice(couponTicket(5_000), TicketBeforeDiscount.regular(Money.of(4_000)), fiveThousand);

            assertThat(price.price()).isEqualTo(Money.of(100));
        }

        @Test
        @DisplayName("지금 받을 수 있는 조기예매가 더 싸면 조기예매")
        void earlyBirdIsBetter() {
            TicketBeforeDiscount newTicket = TicketBeforeDiscount.withEarlyBird(Money.of(50_000), Discount.fixedAmount(Money.of(15_000)));

            assertThat(newPrice(couponTicket(10_000), newTicket, twentyPercent).discountKind()).isEqualTo(DiscountKind.EARLY_BIRD);
        }

        @Test
        @DisplayName("쿠폰을 받지 않은 티켓은 옮길 쿠폰이 없다")
        void ticketWithoutCoupon() {
            TicketPrice price = newPrice(bookedTicket(MARCH_14_19H), TicketBeforeDiscount.regular(Money.of(80_000)), twentyPercent);

            assertThat(price.price()).isEqualTo(Money.of(80_000));
        }

        private TicketPrice newPrice(Ticket replaced, TicketBeforeDiscount newTicket, Discount usedDiscount) {
            return calculator.change(replaced, LONG_AGO, newTicket, Optional.of(usedDiscount), TWO_DAYS_BEFORE).newPrice();
        }

        private static Ticket couponTicket(long discountAmount) {
            return Ticket.issueForBooking(BookingFixtures.BOOKING_ID, BookingFixtures.BOOKING_NUMBER, 1, BookingFixtures.PLAY_ZONE_R,
                    OptionalLong.empty(), List.of(TicketSession.purchased(MARCH_14_19H, new SessionPrice(Money.of(50_000)))),
                    new TicketPrice(Money.of(50_000), DiscountKind.COUPON, Money.of(discountAmount)),
                    QrKey.issue("C".repeat(QrKey.LENGTH)));
        }
    }

    @Nested
    @DisplayName("변경할 수 없을 때")
    class Refusals {

        @Test
        @DisplayName("예매 종료(공연 1시간 전)부터 막힌다 — 취소는 아직 된다")
        void afterBookingClose() {
            Ticket ticket = bookedTicket(MARCH_14_19H);

            assertThat(calculator.refusalOf(ticket, false, korean(2026, 3, 14, 17, 59))).isEmpty();
            assertThat(calculator.refusalOf(ticket, false, korean(2026, 3, 14, 18, 0))).contains(BookingErrorCode.CHANGE_CLOSED);
            assertThatExceptionOfType(RuleViolationException.class)
                    .isThrownBy(() -> calculator.change(ticket, LONG_AGO, TicketBeforeDiscount.regular(Money.of(50_000)), Optional.empty(),
                            korean(2026, 3, 14, 18, 0)))
                    .satisfies(e -> assertThat(e.errorCode()).isEqualTo(BookingErrorCode.CHANGE_CLOSED));
        }

        @Test
        @DisplayName("묶음권, 입장한 티켓, 취소된 티켓")
        void notChangeable() {
            BookingChangeCalculator festival =
                    new BookingChangeCalculator(defaultSettings(), CancellationPolicy.standard(), festivalSchedule());

            assertThat(festival.refusalOf(festivalPassTicket(), false, TWO_DAYS_BEFORE)).contains(BookingErrorCode.BUNDLE_NOT_CHANGEABLE);
            assertThat(calculator.refusalOf(bookedTicket(MARCH_14_19H), true, TWO_DAYS_BEFORE)).contains(BookingErrorCode.CHANGE_AFTER_ENTRY);
            assertThat(calculator.refusalOf(cancelledBookedTicket(MARCH_14_19H), false, TWO_DAYS_BEFORE))
                    .contains(BookingErrorCode.TICKET_CANCELLED_ALREADY);
        }
    }

    private BookingChange change(Ticket replaced, long newBasePrice) {
        return new BookingChange(List.of(calculator.change(replaced, LONG_AGO, TicketBeforeDiscount.regular(Money.of(newBasePrice)),
                Optional.empty(), TWO_DAYS_BEFORE)));
    }
}
