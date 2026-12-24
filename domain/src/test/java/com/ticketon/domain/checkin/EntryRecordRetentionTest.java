package com.ticketon.domain.checkin;

import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_15H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_14_19H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_15_15H;
import static com.ticketon.domain.checkin.CheckinFixtures.MARCH_15_19H;
import static com.ticketon.domain.checkin.CheckinFixtures.march;
import static com.ticketon.domain.checkin.CheckinFixtures.may;
import static com.ticketon.domain.checkin.CheckinFixtures.play;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventSchedule;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("입장 기록 보관 — 행사가 끝난 날부터 30일")
class EntryRecordRetentionTest {

    @Test
    @DisplayName("3/15에 끝난 행사는 4/14까지 남기고 4/15에 지운다. 마지막 회차의 종료 시각을 비웠어도 같다")
    void keepsThirtyDays() {
        assertThat(EntryRecordRetention.isPurgeDue(play(), april(14))).isFalse();
        assertThat(EntryRecordRetention.isPurgeDue(play(), april(15))).isTrue();
    }

    @Test
    @DisplayName("취소된 회차는 세지 않는다. 15일 회차가 취소됐으면 14일부터 센다")
    void ignoresCancelledSessions() {
        assertThat(EntryRecordRetention.isPurgeDue(play(MARCH_15_15H, MARCH_15_19H), april(14))).isTrue();
    }

    @Test
    @DisplayName("모두 취소됐으면 마지막 날짜부터 세고, 회차가 없으면 지울 때가 오지 않는다")
    void allCancelledOrEmpty() {
        EventSchedule cancelled = play(MARCH_14_15H, MARCH_14_19H, MARCH_15_15H, MARCH_15_19H);
        assertThat(EntryRecordRetention.isPurgeDue(cancelled, march(30, 4, 0))).isFalse();
        assertThat(EntryRecordRetention.isPurgeDue(cancelled, april(15))).isTrue();
        assertThat(EntryRecordRetention.isPurgeDue(EventSchedule.timed(1L), may(5, 4, 0))).isFalse();
    }

    private static Instant april(int day) {
        return KoreanTime.toInstant(LocalDateTime.of(2026, 4, day, 4, 0));
    }
}
