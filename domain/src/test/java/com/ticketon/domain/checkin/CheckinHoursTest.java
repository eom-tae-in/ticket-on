package com.ticketon.domain.checkin;

import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_15H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_19H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_15_19H;
import static com.ticketon.domain.checkin.CheckinFixtures.event;
import static com.ticketon.domain.checkin.CheckinFixtures.festival;
import static com.ticketon.domain.checkin.CheckinFixtures.march;
import static com.ticketon.domain.checkin.CheckinFixtures.may;
import static com.ticketon.domain.checkin.CheckinFixtures.play;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventStatus;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("검표 시간 (docs/01 \"검표 계정\", docs/10)")
class CheckinHoursTest {

    @Test
    @DisplayName("마지막 회차가 끝나는 22:00에 닫힌다")
    void closesWhenLastSessionEnds() {
        assertThatCode(() -> hours(festival()).requireOpen(may(5, 21, 59))).doesNotThrowAnyException();
        assertClosed(hours(festival()), may(5, 22, 0));
    }

    @Test
    @DisplayName("종료 시각을 비운 마지막 회차는 그날이 끝날 때까지 열어 둔다")
    void unknownEndLastsUntilMidnight() {
        assertThatCode(() -> hours(play()).requireOpen(march(15, 23, 59))).doesNotThrowAnyException();
        assertClosed(hours(play()), march(16, 0, 0));
    }

    @Test
    @DisplayName("마지막 회차가 취소됐으면 그 앞 회차가 마지막이다")
    void cancelledLastSession() {
        assertClosed(hours(play(MARCH_15_19H)), march(15, 17, 0));
    }

    @Test
    @DisplayName("전부 취소된 행사는 시각과 상관없이 닫혀 있다")
    void cancelledEvent() {
        assertClosed(new CheckinHours(event(EventStatus.CANCELLED), festival()), may(3, 13, 0));
    }

    @Test
    @DisplayName("지금 회차 — 앞 회차가 끝나면 다음 회차로 넘어가고, 취소된 회차는 건너뛴다")
    void currentSession() {
        assertThat(currentSession(play(), march(10, 9, 0))).isEqualTo(MARCH_14_15H);
        assertThat(currentSession(play(), march(14, 16, 59))).isEqualTo(MARCH_14_15H);
        assertThat(currentSession(play(), march(14, 17, 0))).isEqualTo(MARCH_14_19H);
        assertThat(currentSession(play(MARCH_14_15H), march(14, 12, 0))).isEqualTo(MARCH_14_19H);
        assertThat(hours(play()).currentSession(march(16, 0, 0))).isEmpty();
    }

    @Test
    @DisplayName("오늘 회차가 있는지는 한국 날짜로 보고, 취소된 회차는 세지 않는다")
    void sessionToday() {
        assertThat(hours(play()).hasSessionToday(march(14, 0, 0))).isTrue();
        assertThat(hours(play()).hasSessionToday(march(13, 23, 59))).isFalse();
        assertThat(hours(play(MARCH_14_15H, MARCH_14_19H)).hasSessionToday(march(14, 12, 0))).isFalse();
    }

    private static CheckinHours hours(EventSchedule schedule) {
        return new CheckinHours(event(EventStatus.SALES_CLOSED), schedule);
    }

    private static long currentSession(EventSchedule schedule, Instant now) {
        return hours(schedule).currentSession(now).orElseThrow().id().orElseThrow();
    }

    private static void assertClosed(CheckinHours hours, Instant now) {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(() -> hours.requireOpen(now))
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(CheckinErrorCode.CHECKIN_CLOSED));
    }
}
