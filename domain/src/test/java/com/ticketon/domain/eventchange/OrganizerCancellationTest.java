package com.ticketon.domain.eventchange;

import static com.ticketon.domain.eventchange.EventChangeFixtures.MAY_3;
import static com.ticketon.domain.eventchange.EventChangeFixtures.MAY_4;
import static com.ticketon.domain.eventchange.EventChangeFixtures.MAY_5;
import static com.ticketon.domain.eventchange.EventChangeFixtures.NOW;
import static com.ticketon.domain.eventchange.EventChangeFixtures.festival;
import static com.ticketon.domain.eventchange.EventChangeFixtures.korean;
import static com.ticketon.domain.eventchange.EventChangeFixtures.play;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.BookingSettings;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.payment.PaymentHistoryCause;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("취소 · 중단할 회차와 주최자 취소 이력 (docs/04, docs/08)")
class OrganizerCancellationTest {

    @Test
    @DisplayName("회차 취소는 시작 전까지다. 시작했거나 이미 취소한 회차는 거부한다")
    void one() {
        EventSchedule schedule = play(3);

        assertThat(new CancellableSessions(schedule, korean(2026, 5, 1, 19, 29)).one(1)).containsExactly(1L);
        assertRefused(() -> new CancellableSessions(schedule, korean(2026, 5, 1, 19, 30)).one(1), EventChangeErrorCode.SESSION_ALREADY_STARTED);
        schedule.cancelSession(2, NOW);
        assertRefused(() -> new CancellableSessions(schedule, NOW).one(2), EventChangeErrorCode.SESSION_ALREADY_CANCELLED);
    }

    @Test
    @DisplayName("9회차 공연에서 6회차까지 했으면 행사 취소는 남은 3회차만, 사기로 정지하면 지난 회차까지다")
    void all() {
        EventSchedule schedule = play(9);
        CancellableSessions sessions = new CancellableSessions(schedule, korean(2026, 5, 7, 10, 0));

        assertThat(sessions.allUnstarted()).containsExactlyInAnyOrder(7L, 8L, 9L);
        assertThat(sessions.forcedByAdmin(false)).isEqualTo(sessions.allUnstarted());
        assertThat(sessions.forcedByAdmin(true)).hasSize(9);
        assertRefused(() -> new CancellableSessions(schedule, korean(2026, 5, 10, 0, 0)).allUnstarted(), EventChangeErrorCode.NO_SESSION_TO_CANCEL);
    }

    @Test
    @DisplayName("남은 회차가 없어지면 — 공연한 회차가 없으면 행사 취소, 있으면 행사 종료")
    void outcome() {
        EventSchedule schedule = play(2);

        assertThat(new CancellableSessions(schedule, NOW).outcomeOf(Set.of(1L))).isEqualTo(CancellationOutcome.SESSIONS_REMAIN);
        assertThat(new CancellableSessions(schedule, NOW).outcomeOf(Set.of(1L, 2L))).isEqualTo(CancellationOutcome.EVENT_CANCELLED);
        assertThat(new CancellableSessions(schedule, korean(2026, 5, 2, 10, 0)).outcomeOf(Set.of(2L))).isEqualTo(CancellationOutcome.EVENT_ENDS);
    }

    @Test
    @DisplayName("19:30~21:30 공연은 20:30까지, 45분 늦게 시작했으면 21:15까지 멈춘 것만 처리한다")
    void interruptible() {
        Instant now = korean(2026, 5, 1, 21, 20);
        EventSchedule schedule = play(1);
        assertThat(InterruptibleSession.of(schedule, 1, now).refundableUntil()).isEqualTo(korean(2026, 5, 1, 20, 30));

        schedule.recordSessionActualStart(1, korean(2026, 5, 1, 20, 15));
        InterruptibleSession late = InterruptibleSession.of(schedule, 1, now);
        assertThat(late.refundableUntil()).isEqualTo(korean(2026, 5, 1, 21, 15));
        assertThat(late.stopAt(korean(2026, 5, 1, 21, 15)).stoppedAt()).isEqualTo(korean(2026, 5, 1, 21, 15));
        assertRefused(() -> late.stopAt(korean(2026, 5, 1, 21, 16)), EventChangeErrorCode.INTERRUPTION_AFTER_HALF);
    }

    @Test
    @DisplayName("중단한 회차는 취소된 회차가 아니라 끝난 회차이고 두 번 처리하지 않는다")
    void stopped() {
        Instant now = korean(2026, 5, 1, 20, 10);
        EventSchedule schedule = play(1);
        assertRefused(() -> InterruptibleSession.of(schedule, 1, NOW), EventChangeErrorCode.SESSION_NOT_STARTED);

        schedule.stopSession(1, now);

        assertThat(schedule.session(1).isCancelled()).isFalse();
        assertThat(schedule.timesOf(schedule.session(1)).status(BookingSettings.defaults(), now.plusSeconds(1))).isEqualTo(SessionStatus.ENDED);
        assertRefused(() -> InterruptibleSession.of(schedule, 1, now), EventChangeErrorCode.INTERRUPTION_ALREADY_HANDLED);
    }

    @Test
    @DisplayName("불가항력으로 보류한 배상은 한 번만 정한다. 보류한 것이 없으면 정할 것도 없다")
    void decide() {
        OrganizerCancellation typhoon = typhoon(List.of(held(91, 25_000), held(92, 5_000)));
        assertThat(typhoon.decision()).isEqualTo(CompensationDecision.AWAITING);
        assertThat(typhoon.heldTotal()).isEqualTo(Money.of(30_000));

        typhoon.exempt(NOW);

        assertThat(typhoon.decision()).isEqualTo(CompensationDecision.EXEMPTED);
        assertThat(typhoon.decidedAt()).contains(NOW);
        assertRefused(() -> typhoon.pay(NOW), EventChangeErrorCode.COMPENSATION_ALREADY_DECIDED);
        assertRefused(() -> typhoon(List.of()).exempt(NOW), EventChangeErrorCode.COMPENSATION_ALREADY_DECIDED);
    }

    @Test
    @DisplayName("불가항력의 까닭은 공백을 걷어 200자까지다")
    void explanation() {
        assertThat(ForceMajeureExplanation.fromInput("  태풍 경보  ")).contains(new ForceMajeureExplanation("태풍 경보"));
        assertThat(ForceMajeureExplanation.fromInput("   ")).isEmpty();
        assertThat(ForceMajeureExplanation.isAcceptable("가".repeat(200))).isTrue();
        assertThat(ForceMajeureExplanation.isAcceptable("가".repeat(201))).isFalse();
    }

    @Test
    @DisplayName("출연자 변경은 회차형은 시작 전까지, 종일형은 그날 운영이 끝날 때까지 알린다")
    void performerChangeDeadline() {
        PerformerChangeDeadline evening = PerformerChangeDeadline.of(play(1), 1);
        assertThat(evening.closesAt()).isEqualTo(korean(2026, 5, 1, 19, 30));
        assertRefused(() -> evening.requireOpen(korean(2026, 5, 1, 19, 30)), EventChangeErrorCode.PERFORMER_CHANGE_CLOSED);
        assertThat(PerformerChangeDeadline.of(festival(), MAY_3).closesAt()).isEqualTo(korean(2026, 5, 3, 22, 0));
        assertThat(PerformerChange.isAcceptableDescription("주연 김배우 → 이배우")).isTrue();
        assertThat(PerformerChange.isAcceptableDescription("첫 줄\n둘째 줄")).isFalse();
        assertThat(PerformerChange.isAcceptableDescription("가".repeat(101))).isFalse();
    }

    private static OrganizerCancellation typhoon(List<HeldCompensation> held) {
        SessionCancellation cancellation = new SessionCancellation(festival(), Set.of(MAY_4, MAY_5, MAY_3),
                TicketCancellationReason.EVENT_CANCELLED, CancellationCause.FORCE_MAJEURE);
        return OrganizerCancellation.record(cancellation, 8, CancellationInitiator.ORGANIZER, new ForceMajeureExplanation("태풍"), held, NOW);
    }

    private static HeldCompensation held(long bookingId, long won) {
        return new HeldCompensation(bookingId, new TicketCompensation(PaymentHistoryCause.cancellation(TicketCancellationReason.EVENT_CANCELLED),
                List.of(1L), Money.of(won)));
    }

    private static void assertRefused(ThrowingCallable action, EventChangeErrorCode expected) {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(action)
                .satisfies(refused -> assertThat(refused.errorCode()).isEqualTo(expected));
    }
}
