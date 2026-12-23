package com.ticketon.common;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 우리나라 공휴일 — 연도별 목록(docs/16 "공휴일 달력"). 대체공휴일과 선거일을 포함한다.
 * <p>
 * <b>해마다 더한다.</b> 우주항공청이 매년 6월 말 다음 해 월력요항을 발표하면 {@link #HOLIDAYS_BY_YEAR}에 그 해 줄을 더하고, 정부가 임시공휴일을
 * 정하면 그날을 더한다. 외부 달력을 부르지 않는다 — 그쪽이 멈추면 심사 · 정산 기한이 계산되지 않는다.
 * <p>
 * 목록이 없는 해는 공휴일이 없는 것으로 답해 토 · 일만 쉬고, 그 해를 처음 물었을 때 한 번 알린다. 다음 해 목록을 빠뜨린 것을 알아차리게 하기
 * 위해서다.
 */
public final class KoreanHolidays implements HolidayCalendar {

    private static final Map<Integer, Set<MonthDay>> HOLIDAYS_BY_YEAR = Map.of(
            2026, days("01-01", // 1월 1일
                    "02-16", "02-17", "02-18", // 설날
                    "03-01", "03-02", // 3·1절, 대체공휴일
                    "05-01", // 노동절
                    "05-05", // 어린이날
                    "05-24", "05-25", // 부처님 오신 날, 대체공휴일
                    "06-03", // 전국동시지방선거
                    "06-06", // 현충일
                    "07-17", // 제헌절
                    "08-15", "08-17", // 광복절, 대체공휴일
                    "09-24", "09-25", "09-26", // 추석
                    "10-03", "10-05", // 개천절, 대체공휴일
                    "10-09", // 한글날
                    "12-25"), // 기독탄신일
            2027, days("01-01", // 1월 1일
                    "02-06", "02-07", "02-08", "02-09", // 설날, 대체공휴일
                    "03-01", // 3·1절
                    "05-01", "05-03", // 노동절, 대체공휴일
                    "05-05", // 어린이날
                    "05-13", // 부처님 오신 날
                    "06-06", // 현충일
                    "07-17", "07-19", // 제헌절, 대체공휴일
                    "08-15", "08-16", // 광복절, 대체공휴일
                    "09-14", "09-15", "09-16", // 추석
                    "10-03", "10-04", // 개천절, 대체공휴일
                    "10-09", "10-11", // 한글날, 대체공휴일
                    "12-25", "12-27")); // 기독탄신일, 대체공휴일

    private final IntConsumer missingYearNotice;
    private final Set<Integer> noticedYears = ConcurrentHashMap.newKeySet();

    /**
     * @param missingYearNotice 목록이 없는 해를 받는 곳 — 해마다 한 번만 부른다. 설정이 경고 기록을 남기게 한다
     */
    public KoreanHolidays(IntConsumer missingYearNotice) {
        this.missingYearNotice = Objects.requireNonNull(missingYearNotice, "missingYearNotice");
    }

    @Override
    public boolean isHoliday(LocalDate date) {
        Set<MonthDay> holidays = HOLIDAYS_BY_YEAR.get(date.getYear());
        if (holidays == null) {
            if (noticedYears.add(date.getYear())) {
                missingYearNotice.accept(date.getYear());
            }
            return false;
        }
        return holidays.contains(MonthDay.from(date));
    }

    private static Set<MonthDay> days(String... monthDays) {
        return Stream.of(monthDays).map(monthDay -> MonthDay.parse("--" + monthDay)).collect(Collectors.toUnmodifiableSet());
    }
}
