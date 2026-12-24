package com.ticketon.domain.booking;

import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_3;
import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_4;
import static com.ticketon.domain.booking.BookingFixtures.SESSION_MAY_5;
import static com.ticketon.domain.booking.BookingFixtures.festivalDayTickets;
import static com.ticketon.domain.booking.BookingFixtures.festivalPassForfeiting;
import static com.ticketon.domain.booking.BookingFixtures.festivalPassInvitation;
import static com.ticketon.domain.booking.BookingFixtures.festivalPassTicket;
import static com.ticketon.domain.booking.BookingFixtures.festivalSchedule;
import static com.ticketon.domain.booking.BookingFixtures.korean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.SessionPrice;
import com.ticketon.domain.pricing.TicketPrice;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("묶음권 하루 포기 (docs/04 \"묶음권은 바뀐 날만 포기합니다\")")
class BundleDayForfeitTest {

    private static final Instant BOUGHT = korean(2026, 4, 1, 14, 0);
    private static final Instant ANNOUNCED = korean(2026, 4, 25, 10, 0);
    private static final PerformerChange HEADLINER = new PerformerChange(SESSION_MAY_4, "밴드 파도 → 밴드 물결", ANNOUNCED);

    private final BundleDayForfeitJudge judge = new BundleDayForfeitJudge(festivalSchedule(), List.of(HEADLINER));

    @Test
    @DisplayName("89,500원에 산 3일권의 둘째 날 — 그날 몫 29,833원 + 배상 2,983원, 나머지는 59,667원이 남는다")
    void amounts() {
        Ticket pass = Ticket.issueForBooking(BookingFixtures.BOOKING_ID, BookingFixtures.BOOKING_NUMBER, 1, 1, OptionalLong.empty(),
                Stream.of(SESSION_MAY_3, SESSION_MAY_4, SESSION_MAY_5)
                        .map(session -> TicketSession.purchased(session, new SessionPrice(Money.of(35_000)))).toList(),
                new TicketPrice(Money.of(94_500), DiscountKind.COUPON, Money.of(5_000)), QrKey.issue("a".repeat(QrKey.LENGTH)));

        BundleDayForfeit forfeit = BundleDayForfeit.of(pass, SESSION_MAY_4);

        assertThat(forfeit).isEqualTo(new BundleDayForfeit(Money.of(89_500), Money.of(35_000), Money.of(105_000), Money.of(29_833),
                Money.of(2_983)));

        pass.forfeitSession(SESSION_MAY_4, korean(2026, 4, 26, 10, 0));
        pass.recordPartialRefund(forfeit.refundAmount());
        TicketRefund cancellation = new TicketRefundCalculator(CancellationPolicy.standard(), festivalSchedule())
                .refundOf(pass, BOUGHT, false, korean(2026, 4, 26, 11, 0));
        assertThat(cancellation.baseAmount()).isEqualTo(Money.of(59_667));
        assertThat(cancellation.compensation()).isEqualTo(Money.ZERO);
    }

    @Test
    @DisplayName("바뀐 날만, 그날 운영이 끝나기 전까지 포기할 수 있다")
    void onlyChangedDayUntilItEnds() {
        Ticket pass = festivalPassTicket();

        assertThat(refusal(pass, SESSION_MAY_4, korean(2026, 5, 4, 13, 0))).isEmpty();
        assertThat(refusal(pass, SESSION_MAY_4, korean(2026, 5, 4, 22, 0))).contains(BookingErrorCode.FORFEIT_CLOSED);
        assertThat(refusal(pass, SESSION_MAY_5, ANNOUNCED)).contains(BookingErrorCode.FORFEIT_NOT_AVAILABLE);
        assertThat(judge.refusalOf(pass, SESSION_MAY_4, BOUGHT, true, korean(2026, 5, 4, 13, 0))).contains(BookingErrorCode.FORFEIT_AFTER_ENTRY);
    }

    @Test
    @DisplayName("알림 뒤에 산 묶음권은 알고 산 것이라 포기할 수 없다")
    void boughtAfterAnnouncement() {
        assertThat(judge.refusalOf(festivalPassTicket(), SESSION_MAY_4, ANNOUNCED.plusSeconds(1), false, ANNOUNCED.plusSeconds(60)))
                .contains(BookingErrorCode.FORFEIT_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("이미 포기했거나 취소한 티켓, 주최자가 취소한 날은 포기할 것이 없다")
    void nothingToForfeit() {
        Ticket cancelled = festivalPassTicket();
        cancelled.cancel(TicketCancellationReason.AUDIENCE_CANCELLATION, ANNOUNCED);
        EventSchedule dayCancelled = festivalSchedule(Set.of(SESSION_MAY_4));

        assertThat(refusal(festivalPassForfeiting(SESSION_MAY_4), SESSION_MAY_4, ANNOUNCED)).contains(TicketErrorCode.SESSION_ALREADY_FORFEITED);
        assertThat(refusal(cancelled, SESSION_MAY_4, ANNOUNCED)).contains(BookingErrorCode.TICKET_CANCELLED_ALREADY);
        assertThat(new BundleDayForfeitJudge(dayCancelled, List.of(HEADLINER)).refusalOf(festivalPassTicket(), SESSION_MAY_4, BOUGHT, false,
                ANNOUNCED)).contains(BookingErrorCode.FORFEIT_NOT_AVAILABLE);
    }

    @Test
    @DisplayName("1일권과 초대권에는 포기가 없다")
    void onlyBookedBundles() {
        Ticket dayTicket = festivalDayTickets(SESSION_MAY_4, 1).getFirst();

        assertThat(refusal(dayTicket, SESSION_MAY_4, ANNOUNCED)).contains(BookingErrorCode.FORFEIT_NOT_AVAILABLE);
        assertThat(refusal(festivalPassInvitation(), SESSION_MAY_4, ANNOUNCED)).contains(BookingErrorCode.FORFEIT_NOT_AVAILABLE);
        assertThatIllegalArgumentException().isThrownBy(() -> BundleDayForfeit.of(dayTicket, SESSION_MAY_4));
    }

    private Optional<ErrorCode> refusal(Ticket ticket, long sessionId, Instant at) {
        return judge.refusalOf(ticket, sessionId, BOUGHT, false, at);
    }
}
