package com.ticketon.batch.config;

import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.common.HolidayCalendar;
import com.ticketon.common.KoreanHolidays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 영업일 계산 — 서비스가 주입받아 영업일로 정한 기한(주최자 심사 목표 영업일 3일, 정산 목표 영업일 7일 — docs/99 C)을 도메인에 넘긴다.
 * API 서버(com.ticketon.api.config)와 같은 빈을 둔다.
 * <p>
 * 공휴일은 코드에 넣은 연도별 목록({@link KoreanHolidays})을 쓴다. 목록이 없는 해를 만나면 경고를 기록한다 — 토 · 일만 쉬는 것으로 센다.
 */
@Configuration(proxyBeanMethods = false)
public class BusinessDayConfiguration {

    private static final Logger log = LoggerFactory.getLogger(BusinessDayConfiguration.class);

    @Bean
    public HolidayCalendar holidayCalendar() {
        return new KoreanHolidays(year -> log.warn("{}년 공휴일 목록이 없어 토 · 일만 쉬는 것으로 셉니다. KoreanHolidays에 그 해 월력요항을 더해 주세요.", year));
    }

    @Bean
    public BusinessDayCalculator businessDayCalculator(HolidayCalendar holidayCalendar) {
        return new BusinessDayCalculator(holidayCalendar);
    }
}
