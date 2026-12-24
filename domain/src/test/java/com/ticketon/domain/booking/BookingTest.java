package com.ticketon.domain.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.booking.BookedTicket.BookedSession;
import com.ticketon.domain.booking.Booking.ApprovalRequest;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("예매 건")
class BookingTest {

    private static final ApprovalRequest APPROVAL = new ApprovalRequest("toss-key", BookingFixtures.DURING_SALES);
    private static final LocalDate SESSION_DATE = LocalDate.of(2026, 3, 14);

    @Test
    @DisplayName("결제할 금액은 티켓마다 낼 가격의 합이다")
    void amount() {
        assertThat(booking(BookingPaymentStatus.AWAITING_PAYMENT, null).amount()).isEqualTo(Money.of(90_000));
    }

    @Test
    @DisplayName("승인을 요청하면 결과를 받을 때까지 확인 필요이고, 승인되면 결제 완료다")
    void approval() {
        Booking booking = booking(BookingPaymentStatus.AWAITING_PAYMENT, null);

        booking.requestApproval("toss-key", Money.of(90_000), BookingFixtures.DURING_SALES);
        assertThat(booking.status()).isEqualTo(BookingPaymentStatus.NEEDS_CONFIRMATION);
        assertThat(booking.approvalRequest()).contains(APPROVAL);

        booking.confirmPaid(BookingFixtures.DURING_SALES.plusSeconds(2));
        assertThat(booking.status()).isEqualTo(BookingPaymentStatus.PAID);
        assertThat(booking.paidAt()).contains(BookingFixtures.DURING_SALES.plusSeconds(2));
        assertThatIllegalStateException()
                .isThrownBy(() -> booking.requestApproval("toss-key", Money.of(90_000), BookingFixtures.DURING_SALES));
    }

    @Test
    @DisplayName("결제창에서 돌아온 금액이 다르면 승인을 요청하지 않고 결제 대기로 남는다")
    void amountMismatch() {
        Booking booking = booking(BookingPaymentStatus.AWAITING_PAYMENT, null);

        assertThatThrownBy(() -> booking.requestApproval("toss-key", Money.of(100), BookingFixtures.DURING_SALES))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        refused -> assertThat(refused.errorCode()).isEqualTo(BookingErrorCode.PAYMENT_AMOUNT_MISMATCH));
        assertThat(booking.status()).isEqualTo(BookingPaymentStatus.AWAITING_PAYMENT);
    }

    @Test
    @DisplayName("결제 대기와 확인 필요는 실패로 끝낼 수 있고, 끝난 결제는 바꾸지 못한다")
    void failsOnce() {
        for (BookingPaymentStatus unsettled : List.of(BookingPaymentStatus.AWAITING_PAYMENT, BookingPaymentStatus.NEEDS_CONFIRMATION)) {
            Booking booking = booking(unsettled, null);

            booking.fail(BookingPaymentFailure.ABANDONED);

            assertThat(booking.status()).isEqualTo(BookingPaymentStatus.FAILED);
            assertThat(booking.failure()).contains(BookingPaymentFailure.ABANDONED);
            assertThatIllegalStateException().isThrownBy(() -> booking.fail(BookingPaymentFailure.RESTARTED));
        }
        assertThatIllegalStateException().isThrownBy(() -> booking(BookingPaymentStatus.PAID, null).fail(BookingPaymentFailure.RESTARTED));
    }

    @Test
    @DisplayName("실패한 까닭은 결제 실패에만 있다")
    void failureOnlyWhenFailed() {
        assertThatIllegalArgumentException().isThrownBy(() -> booking(BookingPaymentStatus.FAILED, null));
        assertThatIllegalArgumentException().isThrownBy(() -> booking(BookingPaymentStatus.PAID, BookingPaymentFailure.RESTARTED));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"0091", "48291506009", "4829150600911", "48291506009A", ""})
    @DisplayName("예매번호는 숫자 12자리다")
    void numberFormat(String malformed) {
        assertThat(BookingNumber.isValid("482915060091")).isTrue();
        assertThat(BookingNumber.isValid(malformed)).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> new BookingNumber(malformed));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @DisplayName("연령대는 회차 날짜의 만 나이로 정한다 — 생일이 지나야 넘어간다")
    @CsvSource({"2013-01-01, TEENS", "2006-03-15, TEENS", "2006-03-14, TWENTIES", "1996-03-14, THIRTIES", "1986-03-14, FORTIES",
            "1976-03-14, FIFTIES_AND_OVER", "1940-01-01, FIFTIES_AND_OVER"})
    void ageGroup(LocalDate birthDate, BookerAgeGroup expected) {
        assertThat(BookerAgeGroup.of(birthDate, SESSION_DATE)).isEqualTo(expected);
    }

    private static Booking booking(BookingPaymentStatus status, BookingPaymentFailure failure) {
        BookedSession session = new BookedSession(BookingFixtures.MARCH_14_19H, new SessionPrice(Money.of(50_000)));
        List<BookedTicket> tickets = List.of(
                new BookedTicket(BookingFixtures.PLAY_ZONE_R, OptionalLong.of(1L), List.of(session),
                        new TicketPrice(Money.of(50_000), DiscountKind.NONE, Money.ZERO)),
                new BookedTicket(BookingFixtures.PLAY_ZONE_R, OptionalLong.of(2L), List.of(session),
                        new TicketPrice(Money.of(50_000), DiscountKind.COUPON, Money.of(10_000))));
        return Booking.restore(BookingFixtures.BOOKING_ID, new BookingNumber("482915060091"), BookingFixtures.PLAY_EVENT_ID,
                BookingFixtures.AUDIENCE_ID, 900L, null, BookerAgeGroup.TWENTIES, tickets, Set.of(BookingConsentItem.CANCELLATION_POLICY),
                BookingFixtures.DURING_SALES, status, failure,
                status == BookingPaymentStatus.NEEDS_CONFIRMATION || status == BookingPaymentStatus.PAID ? APPROVAL : null,
                status == BookingPaymentStatus.PAID ? BookingFixtures.DURING_SALES : null, null);
    }
}
