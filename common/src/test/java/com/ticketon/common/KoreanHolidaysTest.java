package com.ticketon.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("공휴일 달력 — 연도별 목록 (docs/16 \"공휴일 달력\")")
class KoreanHolidaysTest {

    private final List<Integer> missingYears = new ArrayList<>();
    private final KoreanHolidays holidays = new KoreanHolidays(missingYears::add);

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"2026-12-25", "2027-02-09", "2027-05-03", "2027-07-19", "2027-08-16", "2027-10-04", "2027-10-11", "2027-12-27"})
    @DisplayName("평일에 쉬는 공휴일과 대체공휴일은 쉬는 날이다")
    void weekdayHolidays(LocalDate date) {
        assertThat(holidays.isHoliday(date)).isTrue();
        assertThat(new BusinessDayCalculator(holidays).isBusinessDay(date)).isFalse();
    }

    @Test
    @DisplayName("2027년 공휴일은 대체공휴일까지 24일이다")
    void countOf2027() {
        assertThat(LocalDate.of(2027, 1, 1).datesUntil(LocalDate.of(2028, 1, 1)).filter(holidays::isHoliday)).hasSize(24);
        assertThat(missingYears).isEmpty();
    }

    @Test
    @DisplayName("한글날(금)이 낀 주는 하루 더 걸린다 — 2026-10-08(목) + 영업일 3일 = 10/14(수)")
    void businessDaysSkipHoliday() {
        assertThat(new BusinessDayCalculator(holidays).plusBusinessDays(LocalDate.of(2026, 10, 8), 3)).isEqualTo(LocalDate.of(2026, 10, 14));
    }

    @Test
    @DisplayName("목록이 없는 해는 토 · 일만 쉬고, 그 해를 한 번만 알린다")
    void missingYearNoticedOnce() {
        assertThat(holidays.isHoliday(LocalDate.of(2099, 1, 1))).isFalse();
        assertThat(holidays.isHoliday(LocalDate.of(2099, 12, 25))).isFalse();

        assertThat(missingYears).containsExactly(2099);
    }
}
