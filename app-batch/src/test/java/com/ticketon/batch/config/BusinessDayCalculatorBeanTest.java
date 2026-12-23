package com.ticketon.batch.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.BusinessDayCalculator;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(BusinessDayConfiguration.class)
@DisplayName("배치 서버의 영업일 계산 빈")
class BusinessDayCalculatorBeanTest {

    @Autowired
    private BusinessDayCalculator businessDayCalculator;

    @Test
    @DisplayName("토 · 일과 공휴일을 쉰다 — 2026-10-08(목) + 영업일 3일 = 한글날(금)을 지나 2026-10-14(수)")
    void skipsWeekendsAndHolidays() {
        assertThat(businessDayCalculator.plusBusinessDays(LocalDate.of(2026, 10, 8), 3)).isEqualTo(LocalDate.of(2026, 10, 14));
        assertThat(businessDayCalculator.isBusinessDay(LocalDate.of(2026, 10, 9))).isFalse();
    }
}
