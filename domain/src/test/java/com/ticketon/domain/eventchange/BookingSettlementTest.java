package com.ticketon.domain.eventchange;

import static com.ticketon.domain.eventchange.EventChangeFixtures.MAY_3;
import static com.ticketon.domain.eventchange.EventChangeFixtures.MAY_4;
import static com.ticketon.domain.eventchange.EventChangeFixtures.MAY_5;
import static com.ticketon.domain.eventchange.EventChangeFixtures.NOW;
import static com.ticketon.domain.eventchange.EventChangeFixtures.couponPass;
import static com.ticketon.domain.eventchange.EventChangeFixtures.dayTicket;
import static com.ticketon.domain.eventchange.EventChangeFixtures.festival;
import static com.ticketon.domain.eventchange.EventChangeFixtures.festivalPass;
import static com.ticketon.domain.eventchange.EventChangeFixtures.invited;
import static com.ticketon.domain.eventchange.EventChangeFixtures.paid;
import static com.ticketon.domain.eventchange.EventChangeFixtures.play;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.payment.PaymentHistoryEntryKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("회차 단위 취소의 환불과 배상 (docs/08 \"주최자 귀책\")")
class BookingSettlementTest {

    @Test
    @DisplayName("3일권 130,200원의 토요일 취소 — 46,500원 환불 + 4,650원 배상, 티켓은 그대로")
    void festivalPassLosesSaturday() {
        Ticket pass = festivalPass(1, 1);
        PaymentHistory history = paid(pass);

        BookingSettlement settled = settle(cancelling(Set.of(MAY_4), CancellationCause.ORGANIZER_CIRCUMSTANCES), history, pass);

        assertThat(settled.keptBundles()).containsExactly(pass);
        assertThat(settled.refundTotal()).isEqualTo(Money.of(46_500));
        assertThat(settled.compensationTotal()).isEqualTo(Money.of(4_650));
        assertThat(pass.isCancelled()).isFalse();
        assertThat(pass.refundBaseAmount()).isEqualTo(Money.of(83_700));
        assertThat(history.netPaidAmount()).isEqualTo(Money.of(83_700));
        assertThat(history.totalOf(PaymentHistoryEntryKind.COMPENSATION)).isEqualTo(Money.of(4_650));
    }

    @Test
    @DisplayName("쿠폰을 쓴 89,500원 3일권의 둘째 날 — 29,833원 + 2,983원")
    void couponPassLosesSecondDay() {
        Ticket pass = couponPass(1, 1);

        BookingSettlement settled = settle(cancelling(Set.of(MAY_4), CancellationCause.ORGANIZER_CIRCUMSTANCES), paid(pass), pass);

        assertThat(settled.refundTotal()).isEqualTo(Money.of(29_833));
        assertThat(settled.compensationTotal()).isEqualTo(Money.of(2_983));
    }

    @Test
    @DisplayName("만석 360만원 회차 취소 — 전액 환불, 배상 합 360,000원")
    void fullHouse() {
        List<Ticket> tickets = new ArrayList<>();
        for (int sequence = 1; sequence <= 120; sequence++) {
            tickets.add(dayTicket(sequence, sequence, 1, 30_000));
        }
        PaymentHistory history = PaymentHistory.startWithBookingPayment(tickets, EventChangeFixtures.BOUGHT);
        SessionCancellation cancellation = new SessionCancellation(play(1), Set.of(1L), TicketCancellationReason.SESSION_CANCELLED,
                CancellationCause.ORGANIZER_CIRCUMSTANCES);

        BookingSettlement settled = BookingSettlement.settle(cancellation, tickets, history, NOW);

        assertThat(settled.refundTotal()).isEqualTo(Money.of(3_600_000));
        assertThat(settled.compensationTotal()).isEqualTo(Money.of(360_000));
        assertThat(tickets).allSatisfy(ticket -> assertThat(ticket.cancellation().orElseThrow().reason())
                .isEqualTo(TicketCancellationReason.SESSION_CANCELLED));
        assertThat(history.netPaidAmount()).isEqualTo(Money.ZERO);
    }

    @Test
    @DisplayName("불가항력이면 환불은 바로 나가고 배상은 보류한다 — 확인 뒤 같은 까닭으로 내역에 남길 수 있다")
    void forceMajeureHoldsCompensation() {
        Ticket pass = festivalPass(1, 1);
        Ticket saturdayOnly = dayTicket(2, 2, MAY_4, 50_000);
        PaymentHistory history = paid(pass, saturdayOnly);

        BookingSettlement settled = settle(cancelling(Set.of(MAY_4), CancellationCause.FORCE_MAJEURE), history, pass, saturdayOnly);

        assertThat(settled.held()).isTrue();
        assertThat(settled.refundTotal()).isEqualTo(Money.of(96_500));
        assertThat(settled.compensations()).containsExactly(
                new TicketCompensation(PaymentHistoryCause.cancellation(TicketCancellationReason.SESSION_CANCELLED), List.of(2L), Money.of(5_000)),
                new TicketCompensation(PaymentHistoryCause.bundleDayShare(MAY_4), List.of(1L), Money.of(4_650)));
        assertThat(history.totalOf(PaymentHistoryEntryKind.COMPENSATION)).isEqualTo(Money.ZERO);

        history.recordCompensation(PaymentHistoryCause.bundleDayShare(MAY_4), List.of(pass), Money.of(4_650), NOW.plusSeconds(60));
        assertThat(history.totalOf(PaymentHistoryEntryKind.COMPENSATION)).isEqualTo(Money.of(4_650));
    }

    @Test
    @DisplayName("행사가 통째로 취소되면 3일권도 취소되고 낸 돈 전부와 그 10%가 나간다")
    void wholeEventCancelsPass() {
        Ticket pass = couponPass(1, 1);
        PaymentHistory history = paid(pass);
        SessionCancellation cancellation = new SessionCancellation(festival(), Set.of(MAY_3, MAY_4, MAY_5),
                TicketCancellationReason.EVENT_CANCELLED, CancellationCause.ORGANIZER_CIRCUMSTANCES);

        BookingSettlement settled = settle(cancellation, history, pass);

        assertThat(settled.cancelledTickets()).containsExactly(pass);
        assertThat(settled.refundTotal()).isEqualTo(Money.of(89_500));
        assertThat(settled.compensationTotal()).isEqualTo(Money.of(8_950));
    }

    @Test
    @DisplayName("토요일을 먼저 돌려받은 3일권의 남은 날이 모두 취소되면 나머지만 돌려준다 — 두 번 돌려주지 않는다")
    void remainingDaysAfterEarlierCancellation() {
        Ticket pass = festivalPass(1, 1);
        PaymentHistory history = paid(pass);
        EventSchedule schedule = festival();
        settle(cancelling(Set.of(MAY_4), CancellationCause.ORGANIZER_CIRCUMSTANCES), history, pass);
        schedule.cancelSession(MAY_4, NOW);

        BookingSettlement settled = settle(new SessionCancellation(schedule, Set.of(MAY_3, MAY_5), TicketCancellationReason.EVENT_CANCELLED,
                CancellationCause.ORGANIZER_CIRCUMSTANCES), history, pass);

        assertThat(settled.cancelledTickets()).containsExactly(pass);
        assertThat(settled.refundTotal()).isEqualTo(Money.of(83_700));
        assertThat(settled.compensationTotal()).isEqualTo(Money.of(8_370));
        assertThat(history.netPaidAmount()).isEqualTo(Money.ZERO);
    }

    @Test
    @DisplayName("지연 환급을 받은 표가 그날 중단되면 나머지만 돌려주고, 배상은 입장료 전체의 10%다")
    void interruptedAfterDelay() {
        Ticket ticket = dayTicket(1, 1, MAY_4, 50_000);
        PaymentHistory history = paid(ticket);
        PerformanceDelay.refund(List.of(ticket), MAY_4, history, NOW);

        BookingSettlement settled = settle(new SessionCancellation(festival(), Set.of(MAY_4), TicketCancellationReason.PERFORMANCE_STOPPED,
                CancellationCause.ORGANIZER_CIRCUMSTANCES), history, ticket);

        assertThat(settled.refundTotal()).isEqualTo(Money.of(45_000));
        assertThat(settled.compensationTotal()).isEqualTo(Money.of(5_000));
    }

    @Test
    @DisplayName("포기한 날, 이미 취소한 표, 다른 날 표에는 닿지 않는다")
    void leavesOthersAlone() {
        Ticket forfeited = festivalPass(1, 1);
        Ticket cancelled = dayTicket(2, 2, MAY_4, 50_000);
        Ticket sunday = dayTicket(3, 3, MAY_5, 50_000);
        PaymentHistory history = paid(forfeited, cancelled, sunday);
        forfeited.forfeitSession(MAY_4, NOW);
        cancelled.cancel(TicketCancellationReason.AUDIENCE_CANCELLATION, NOW);

        BookingSettlement settled = settle(cancelling(Set.of(MAY_4), CancellationCause.ORGANIZER_CIRCUMSTANCES), history, forfeited, cancelled,
                sunday);

        assertThat(settled.isEmpty()).isTrue();
        assertThat(settled.refundTotal()).isEqualTo(Money.ZERO);
    }

    @Test
    @DisplayName("초대권은 돈 없이 같은 사유로 취소되고, 여러 날 초대는 그날만 빠진다")
    void invitations() {
        SessionCancellation saturday = cancelling(Set.of(MAY_4), CancellationCause.ORGANIZER_CIRCUMSTANCES);

        assertThat(saturday.cancelsWhole(invited(1, MAY_4))).isTrue();
        assertThat(saturday.cancelsWhole(invited(2, MAY_3, MAY_4))).isFalse();
        assertThat(saturday.affects(invited(2, MAY_3, MAY_4))).isTrue();
        assertThat(saturday.affects(invited(3, MAY_3))).isFalse();
    }

    @Test
    @DisplayName("8회차 중 5회차를 공연한 뒤 행사 취소 — 남은 3회차만 취소한다")
    void onlyUnstartedSessions() {
        EventSchedule schedule = play(8);

        List<Long> unstarted = schedule.unstartedSessions(EventChangeFixtures.korean(2026, 5, 5, 19, 30)).stream()
                .map(EventSession::id).map(id -> id.orElseThrow()).toList();

        assertThat(unstarted).containsExactly(6L, 7L, 8L);
    }

    private static SessionCancellation cancelling(Set<Long> sessionIds, CancellationCause cause) {
        return new SessionCancellation(festival(), sessionIds, TicketCancellationReason.SESSION_CANCELLED, cause);
    }

    private static BookingSettlement settle(SessionCancellation cancellation, PaymentHistory history, Ticket... tickets) {
        return BookingSettlement.settle(cancellation, List.of(tickets), history, NOW);
    }
}
