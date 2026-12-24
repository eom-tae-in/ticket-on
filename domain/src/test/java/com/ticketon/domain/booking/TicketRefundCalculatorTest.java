package com.ticketon.domain.booking;

import static com.ticketon.domain.booking.BookingFixtures.MARCH_14_15H;
import static com.ticketon.domain.booking.BookingFixtures.MARCH_15_19H;
import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_3;
import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_4;
import static com.ticketon.domain.booking.BookingFixtures.bookedTicket;
import static com.ticketon.domain.booking.BookingFixtures.cancelledBookedTicket;
import static com.ticketon.domain.booking.BookingFixtures.eightPerformances;
import static com.ticketon.domain.booking.BookingFixtures.festivalDayTickets;
import static com.ticketon.domain.booking.BookingFixtures.festivalPassForfeiting;
import static com.ticketon.domain.booking.BookingFixtures.festivalPassTicket;
import static com.ticketon.domain.booking.BookingFixtures.festivalSchedule;
import static com.ticketon.domain.booking.BookingFixtures.invitationTicket;
import static com.ticketon.domain.booking.BookingFixtures.korean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.policy.CancellationFeeTier;
import com.ticketon.domain.policy.Percent;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("취소 환불 계산 (docs/08 \"법적 기준\" · \"취소\")")
class TicketRefundCalculatorTest {

    /** 24시간 예외가 닿지 않게 오래전에 산 티켓. */
    private static final Instant LONG_AGO = korean(2026, 3, 1, 14, 0);

    private final TicketRefundCalculator play = new TicketRefundCalculator(CancellationPolicy.standard(), eightPerformances());
    private final TicketRefundCalculator festival = new TicketRefundCalculator(CancellationPolicy.standard(), festivalSchedule());

    @Nested
    @DisplayName("공제율 구간 — 3/15 19:00 공연, 50,000원")
    class Tiers {

        @ParameterizedTest(name = "3/{0} → {1}일 전 → 공제 {2}% → 환불 {3}원")
        @CsvSource({
                "5, 10, 0, 50000",
                "6, 9, 10, 45000",
                "8, 7, 10, 45000",
                "9, 6, 20, 40000",
                "12, 3, 20, 40000",
                "13, 2, 30, 35000",
                "14, 1, 30, 35000",
                "15, 0, 90, 5000",
        })
        void boundaries(int day, long daysBefore, int rate, long refund) {
            TicketRefund result = play.refundOf(bookedTicket(MARCH_15_19H), LONG_AGO, false, korean(2026, 3, day, 10, 0));

            assertThat(result.viewingDate()).isEqualTo(LocalDate.of(2026, 3, 15));
            assertThat(result.daysBefore()).isEqualTo(daysBefore);
            assertThat(result.deductionRate()).isEqualTo(Percent.of(rate));
            assertThat(result.deduction()).isEqualTo(Money.of(50_000 - refund));
            assertThat(result.refundAmount()).isEqualTo(Money.of(refund));
            assertThat(result.compensation()).isEqualTo(Money.ZERO);
        }

        @Test
        @DisplayName("관리자 대신 취소 — 3/12 23:55에 문의했으면 3/13에 처리해도 3일 전 20%다")
        void inquiryTime() {
            Ticket ticket = bookedTicket(MARCH_15_19H);

            assertThat(play.refundOf(ticket, LONG_AGO, false, korean(2026, 3, 12, 23, 55)).deductionRate()).isEqualTo(Percent.of(20));
            assertThat(play.refundOf(ticket, LONG_AGO, false, korean(2026, 3, 13, 10, 0)).deductionRate()).isEqualTo(Percent.of(30));
        }

        @Test
        @DisplayName("주최자가 관대하게 조정한 규정을 따른다 — 3일 전까지 전액")
        void adjustedPolicy() {
            CancellationPolicy generous = CancellationPolicy.of(List.of(new CancellationFeeTier(3, Percent.of(0)),
                    new CancellationFeeTier(1, Percent.of(30)), new CancellationFeeTier(0, Percent.of(90))));

            TicketRefund result = new TicketRefundCalculator(generous, eightPerformances())
                    .refundOf(bookedTicket(MARCH_15_19H), LONG_AGO, false, korean(2026, 3, 12, 10, 0));

            assertThat(result.refundAmount()).isEqualTo(Money.of(50_000));
        }

        @Test
        @DisplayName("공제액은 원 미만을 버린다 — 33,333원의 10%는 3,333원")
        void roundsDeductionDown() {
            TicketRefund result = play.refundOf(ticketOf(1, 33_333), LONG_AGO, false, korean(2026, 3, 8, 10, 0));

            assertThat(result.deduction()).isEqualTo(Money.of(3_333));
            assertThat(result.refundAmount()).isEqualTo(Money.of(30_000));
        }
    }

    @Nested
    @DisplayName("예매 직후 예외 — 24시간 이내이고 관람일 3일 전까지면 전액")
    class RightAfterBooking {

        @Test
        @DisplayName("3일 전에 사서 24시간 안에, 아직 3일 전일 때 취소하면 전액")
        void withinDayAndThreeDaysBefore() {
            assertThat(rate(korean(2026, 3, 12, 9, 0), korean(2026, 3, 12, 23, 0))).isEqualTo(Percent.of(0));
        }

        @Test
        @DisplayName("24시간이 지나지 않았어도 관람일 2일 전이면 30%")
        void twoDaysBefore() {
            assertThat(rate(korean(2026, 3, 12, 23, 0), korean(2026, 3, 13, 0, 0))).isEqualTo(Percent.of(30));
        }

        @Test
        @DisplayName("꼭 24시간까지는 전액이고, 지나면 구간대로")
        void exactlyDay() {
            Instant purchasedAt = korean(2026, 3, 9, 14, 0);

            assertThat(rate(purchasedAt, korean(2026, 3, 10, 14, 0))).isEqualTo(Percent.of(0));
            assertThat(rate(purchasedAt, korean(2026, 3, 10, 14, 0).plusMillis(1))).isEqualTo(Percent.of(20));
        }

        private Percent rate(Instant purchasedAt, Instant at) {
            return play.refundOf(bookedTicket(MARCH_15_19H), purchasedAt, false, at).deductionRate();
        }
    }

    @Nested
    @DisplayName("티켓에 붙은 권리")
    class Rights {

        @Test
        @DisplayName("공제 면제가 붙으면 당일에도 전액, 배상은 없다")
        void exempt() {
            Ticket ticket = bookedTicket(MARCH_15_19H);
            ticket.exemptFromDeduction(DeductionExemptionCause.POSTPONEMENT);

            TicketRefund result = play.refundOf(ticket, LONG_AGO, false, korean(2026, 3, 15, 18, 59));

            assertThat(result.refundAmount()).isEqualTo(Money.of(50_000));
            assertThat(result.totalReturned()).isEqualTo(Money.of(50_000));
        }

        @Test
        @DisplayName("출연자가 바뀌었으면 전액 + 10% 배상")
        void performerChange() {
            Ticket ticket = bookedTicket(MARCH_15_19H);
            ticket.exemptFromDeduction(DeductionExemptionCause.PERFORMER_CHANGE);

            TicketRefund result = play.refundOf(ticket, LONG_AGO, false, korean(2026, 3, 14, 10, 0));

            assertThat(result.refundAmount()).isEqualTo(Money.of(50_000));
            assertThat(result.compensation()).isEqualTo(Money.of(5_000));
            assertThat(result.totalReturned()).isEqualTo(Money.of(55_000));
        }

        @Test
        @DisplayName("출연자가 바뀐 종일형은 그날 입장 전까지 — 전날 자정 마감보다 우선하고, 운영이 끝나면 닫힌다")
        void performerChangeOnAllDay() {
            Ticket ticket = festivalDayTickets(SESSION_MAY_3, 1).getFirst();
            ticket.exemptFromDeduction(DeductionExemptionCause.PERFORMER_CHANGE);

            assertThat(festival.refusalOf(ticket, false, korean(2026, 5, 3, 21, 59))).isEmpty();
            assertThat(festival.refusalOf(ticket, true, korean(2026, 5, 3, 14, 0))).contains(BookingErrorCode.CANCELLATION_AFTER_ENTRY);
            assertThat(festival.refusalOf(ticket, false, korean(2026, 5, 3, 22, 0))).contains(BookingErrorCode.CANCELLATION_CLOSED);
        }
    }

    @Nested
    @DisplayName("취소할 수 없을 때")
    class Refusals {

        @Test
        @DisplayName("회차형은 시작하는 순간부터 막힌다")
        void timedDeadline() {
            Ticket ticket = bookedTicket(MARCH_15_19H);

            assertThat(play.refusalOf(ticket, false, korean(2026, 3, 15, 19, 0).minusMillis(1))).isEmpty();
            assertThat(play.refusalOf(ticket, false, korean(2026, 3, 15, 19, 0))).contains(BookingErrorCode.CANCELLATION_CLOSED);
            assertThatExceptionOfType(RuleViolationException.class)
                    .isThrownBy(() -> play.refundOf(ticket, LONG_AGO, false, korean(2026, 3, 15, 19, 0)))
                    .satisfies(e -> assertThat(e.errorCode()).isEqualTo(BookingErrorCode.CANCELLATION_CLOSED));
        }

        @Test
        @DisplayName("종일형은 당일에 취소할 수 없다 — 전날 자정까지")
        void allDayDeadline() {
            Ticket ticket = festivalDayTickets(SESSION_MAY_3, 1).getFirst();

            assertThat(festival.refusalOf(ticket, false, korean(2026, 5, 2, 23, 59))).isEmpty();
            assertThat(festival.refusalOf(ticket, false, korean(2026, 5, 3, 0, 0))).contains(BookingErrorCode.CANCELLATION_CLOSED);
        }

        @Test
        @DisplayName("입장 기록이 있거나 이미 취소된 티켓")
        void enteredOrCancelled() {
            Instant at = korean(2026, 3, 9, 10, 0);

            assertThat(play.refusalOf(bookedTicket(MARCH_15_19H), true, at)).contains(BookingErrorCode.CANCELLATION_AFTER_ENTRY);
            assertThat(play.refusalOf(cancelledBookedTicket(MARCH_15_19H), false, at)).contains(BookingErrorCode.TICKET_CANCELLED_ALREADY);
        }

        @Test
        @DisplayName("초대권은 환불 계산을 하지 않는다")
        void invitation() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> play.refusalOf(invitationTicket(MARCH_14_15H), false, korean(2026, 3, 9, 10, 0)));
        }
    }

    @Nested
    @DisplayName("묶음권 — 3일권 130,200원, 5/3 · 5/4 · 5/5")
    class Bundle {

        @Test
        @DisplayName("공제 기준일은 가장 이른 날이다")
        void earliestDay() {
            TicketRefund result = festival.refundOf(festivalPassTicket(), LONG_AGO, false, korean(2026, 5, 1, 10, 0));

            assertThat(result.viewingDate()).isEqualTo(LocalDate.of(2026, 5, 3));
            assertThat(result.refundAmount()).isEqualTo(Money.of(91_140));
        }

        @Test
        @DisplayName("토요일이 취소돼 46,500원을 돌려받았으면 83,700원이 기준이다")
        void partlyRefunded() {
            Ticket ticket = festivalPassTicket();
            ticket.recordPartialRefund(Money.of(46_500));

            TicketRefund result = new TicketRefundCalculator(CancellationPolicy.standard(), festivalSchedule(Set.of(SESSION_MAY_4)))
                    .refundOf(ticket, LONG_AGO, false, korean(2026, 4, 25, 10, 0));

            assertThat(result.baseAmount()).isEqualTo(Money.of(83_700));
            assertThat(result.deduction()).isEqualTo(Money.of(8_370));
            assertThat(result.refundAmount()).isEqualTo(Money.of(75_330));
        }

        @Test
        @DisplayName("첫날이 취소되거나 첫날을 포기했으면 둘째 날이 기준일이자 마감이다")
        void firstDayGone() {
            Instant onFirstDay = korean(2026, 5, 3, 10, 0);
            TicketRefundCalculator firstDayCancelled =
                    new TicketRefundCalculator(CancellationPolicy.standard(), festivalSchedule(Set.of(SESSION_MAY_3)));

            assertThat(firstDayCancelled.refundOf(festivalPassTicket(), LONG_AGO, false, onFirstDay).viewingDate())
                    .isEqualTo(LocalDate.of(2026, 5, 4));
            assertThat(festival.refundOf(festivalPassForfeiting(SESSION_MAY_3), LONG_AGO, false, onFirstDay).daysBefore()).isEqualTo(1);
            assertThat(festival.refusalOf(festivalPassTicket(), false, onFirstDay)).contains(BookingErrorCode.CANCELLATION_CLOSED);
        }

        @Test
        @DisplayName("남은 날이 없으면 취소할 것도 없다")
        void nothingLeft() {
            TicketRefundCalculator allCancelled = new TicketRefundCalculator(CancellationPolicy.standard(),
                    festivalSchedule(Set.of(SESSION_MAY_3, SESSION_MAY_4, BookingFixtures.SESSION_MAY_5)));

            assertThat(allCancelled.refusalOf(festivalPassTicket(), false, korean(2026, 4, 25, 10, 0)))
                    .contains(BookingErrorCode.CANCELLATION_CLOSED);
        }
    }

    @Nested
    @DisplayName("수량형은 비싼 것부터")
    class MostExpensiveFirst {

        @Test
        @DisplayName("조기예매 40,000원 2매와 정가 50,000원 2매에서 3매 → 정가 2매, 조기예매 1매")
        void expensiveFirst() {
            List<Ticket> tickets = List.of(ticketOf(1, 40_000), ticketOf(2, 40_000), ticketOf(3, 50_000), ticketOf(4, 50_000));

            assertThat(TicketRefundCalculator.mostExpensiveFirst(tickets, 3)).extracting(Ticket::sequence).containsExactly(4, 3, 2);
        }

        @Test
        @DisplayName("가진 것보다 많이 취소할 수 없다")
        void tooMany() {
            List<Ticket> tickets = List.of(ticketOf(1, 40_000));

            assertThatIllegalArgumentException().isThrownBy(() -> TicketRefundCalculator.mostExpensiveFirst(tickets, 2));
            assertThatIllegalArgumentException().isThrownBy(() -> TicketRefundCalculator.mostExpensiveFirst(tickets, 0));
        }
    }

    private static Ticket ticketOf(int sequence, long won) {
        return Ticket.issueForBooking(BookingFixtures.BOOKING_ID, BookingFixtures.BOOKING_NUMBER, sequence, BookingFixtures.STANDING_A,
                OptionalLong.empty(), List.of(TicketSession.purchased(MARCH_15_19H, new SessionPrice(Money.of(won)))),
                new TicketPrice(Money.of(won), DiscountKind.NONE, Money.ZERO),
                QrKey.issue(String.valueOf((char) ('A' + sequence)).repeat(QrKey.LENGTH)));
    }
}
