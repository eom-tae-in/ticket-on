package com.ticketon.domain.eventchange;

import static com.ticketon.domain.eventchange.EventChangeFixtures.MAY_4;
import static com.ticketon.domain.eventchange.EventChangeFixtures.NOW;
import static com.ticketon.domain.eventchange.EventChangeFixtures.dayTicket;
import static com.ticketon.domain.eventchange.EventChangeFixtures.evening;
import static com.ticketon.domain.eventchange.EventChangeFixtures.festivalPass;
import static com.ticketon.domain.eventchange.EventChangeFixtures.korean;
import static com.ticketon.domain.eventchange.EventChangeFixtures.paid;
import static com.ticketon.domain.eventchange.EventChangeFixtures.play;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.event.TimedSessionTime;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentHistoryEntryKind;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("공연 중단과 공연 지연 판정 (docs/08)")
class PerformanceJudgementTest {

    private static final Instant STARTS = korean(2026, 5, 1, 19, 30);
    private static final Instant NEXT_DAY = korean(2026, 5, 2, 10, 0);

    @Test
    @DisplayName("2시간 공연이 40분 만에 멈추면 처리하고, 70분이면 처리하지 않는다. 딱 절반은 처리한다")
    void interruption() {
        assertThatCode(() -> stoppedAfter(40)).doesNotThrowAnyException();
        assertThatCode(() -> stoppedAfter(60)).doesNotThrowAnyException();
        assertRefused(() -> stoppedAfter(70), EventChangeErrorCode.INTERRUPTION_AFTER_HALF);
    }

    @Test
    @DisplayName("늦게 시작한 회차는 실제로 시작한 때부터 센다")
    void interruptionAfterLateStart() {
        Instant late = STARTS.plus(Duration.ofMinutes(45));

        assertThatCode(() -> PerformanceInterruption.judge(evening(), late, STARTS.plus(Duration.ofMinutes(100)), NEXT_DAY))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("시작 전, 지금보다 뒤, 종료 시각이 없는 회차는 판정하지 않는다")
    void interruptionRefused() {
        SessionTimes openEnded = SessionTimes.timed(LocalDate.of(2026, 5, 1), TimedSessionTime.startingAt(LocalTime.of(19, 30)));

        assertRefused(() -> PerformanceInterruption.judge(evening(), STARTS, STARTS, STARTS.minusSeconds(1)),
                EventChangeErrorCode.SESSION_NOT_STARTED);
        assertRefused(() -> PerformanceInterruption.judge(evening(), STARTS, STARTS.plusSeconds(600), STARTS.plusSeconds(300)),
                EventChangeErrorCode.STOPPED_TIME_OUT_OF_RANGE);
        assertRefused(() -> PerformanceInterruption.judge(openEnded, STARTS, STARTS.plusSeconds(600), NEXT_DAY),
                EventChangeErrorCode.SESSION_END_TIME_REQUIRED);
    }

    @Test
    @DisplayName("19:30 공연이 20:15에 시작하면 처리하고, 19:40이면 처리하지 않는다. 딱 30분은 처리한다")
    void delay() {
        assertThat(PerformanceDelay.judge(evening(), korean(2026, 5, 1, 20, 15), NEXT_DAY).delay()).isEqualTo(Duration.ofMinutes(45));
        assertThatCode(() -> PerformanceDelay.judge(evening(), korean(2026, 5, 1, 20, 0), NEXT_DAY)).doesNotThrowAnyException();
        assertRefused(() -> PerformanceDelay.judge(evening(), korean(2026, 5, 1, 19, 40), NEXT_DAY), EventChangeErrorCode.DELAY_TOO_SHORT);
        assertRefused(() -> PerformanceDelay.judge(evening(), korean(2026, 5, 1, 22, 0), NEXT_DAY),
                EventChangeErrorCode.ACTUAL_START_OUT_OF_RANGE);
    }

    @Test
    @DisplayName("지연 처리는 행사 종료 30일까지다")
    void delayDeadline() {
        Instant ended = korean(2026, 5, 1, 21, 30);

        assertThatCode(() -> PerformanceDelay.requireOpen(null, NEXT_DAY)).doesNotThrowAnyException();
        assertThatCode(() -> PerformanceDelay.requireOpen(ended, korean(2026, 5, 31, 21, 0))).doesNotThrowAnyException();
        assertRefused(() -> PerformanceDelay.requireOpen(ended, korean(2026, 6, 1, 21, 30)), EventChangeErrorCode.DELAY_HANDLING_CLOSED);
    }

    @Test
    @DisplayName("입장한 티켓마다 결제 금액의 10%, 묶음권은 그날 몫의 10%를 돌려준다")
    void delayRefund() {
        Ticket saturday = dayTicket(1, 1, MAY_4, 50_000);
        Ticket pass = festivalPass(2, 2);
        PaymentHistory history = paid(saturday, pass);

        PerformanceDelay.refund(List.of(saturday, pass), MAY_4, history, NOW);

        assertThat(history.totalOf(PaymentHistoryEntryKind.DELAY_REFUND)).isEqualTo(Money.of(9_650));
        assertThat(saturday.refundBaseAmount()).isEqualTo(Money.of(45_000));
        assertThat(pass.refundBaseAmount()).isEqualTo(Money.of(125_550));
    }

    @Test
    @DisplayName("지연을 처리할 회차 — 20:00부터 대상이고, 한 번만 하고, 멈추거나 취소한 회차는 아니다")
    void delayable() {
        Instant now = korean(2026, 5, 1, 20, 30);
        EventSchedule schedule = play(2);
        assertRefused(() -> DelayableSession.of(schedule, 2, now), EventChangeErrorCode.SESSION_NOT_STARTED);
        DelayableSession session = DelayableSession.of(schedule, 1, now);
        assertThat(session.refundableFrom()).isEqualTo(korean(2026, 5, 1, 20, 0));
        assertThat(session.closesAt()).isEqualTo(korean(2026, 6, 1, 21, 30));

        schedule.recordSessionActualStart(1, session.startedAt(korean(2026, 5, 1, 20, 15)).actualStart());
        assertRefused(() -> DelayableSession.of(schedule, 1, now), EventChangeErrorCode.DELAY_ALREADY_HANDLED);
        schedule.stopSession(1, now);
        assertRefused(() -> DelayableSession.of(schedule, 1, now), EventChangeErrorCode.INTERRUPTION_ALREADY_HANDLED);
        assertRefused(() -> DelayableSession.of(play(2), 1, korean(2026, 6, 2, 0, 0)), EventChangeErrorCode.DELAY_HANDLING_CLOSED);
    }

    @Test
    @DisplayName("불가항력 확인은 행사가 끝나고 영업일 7일까지이고, 하루 남으면 다가온 것이다")
    void forceMajeureDeadline() {
        BusinessDayCalculator calculator = new BusinessDayCalculator(date -> false);
        ForceMajeureReviewDeadline deadline = ForceMajeureReviewDeadline.of(LocalDate.of(2026, 5, 1), calculator);

        assertThat(deadline.dueDate()).isEqualTo(LocalDate.of(2026, 5, 12));
        assertThat(deadline.isApproaching(LocalDate.of(2026, 5, 8), calculator)).isFalse();
        assertThat(deadline.isApproaching(LocalDate.of(2026, 5, 11), calculator)).isTrue();
        assertThat(deadline.isApproaching(LocalDate.of(2026, 5, 20), calculator)).isTrue();
    }

    private static PerformanceInterruption stoppedAfter(int minutes) {
        return PerformanceInterruption.judge(evening(), STARTS, STARTS.plus(Duration.ofMinutes(minutes)), NEXT_DAY);
    }

    private static void assertRefused(ThrowingCallable action, EventChangeErrorCode expected) {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(action)
                .satisfies(refused -> assertThat(refused.errorCode()).isEqualTo(expected));
    }
}
