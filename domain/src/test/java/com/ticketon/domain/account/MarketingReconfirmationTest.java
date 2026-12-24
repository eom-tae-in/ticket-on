package com.ticketon.domain.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.common.KoreanTime;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("마케팅 수신 동의 2년 재확인 시점")
class MarketingReconfirmationTest {

    private static final Instant AGREED = at(2026, 3, 1, 21);

    @Test
    @DisplayName("2년이 된 날부터다. 하루 전은 아니다")
    void dueOnTheDay() {
        assertThat(MarketingReconfirmation.isDue(AGREED, Optional.empty(), at(2028, 2, 29, 10))).isFalse();
        assertThat(MarketingReconfirmation.isDue(AGREED, Optional.empty(), at(2028, 3, 1, 10))).isTrue();
    }

    @Test
    @DisplayName("한 번 안내했으면 그날부터 다시 2년을 센다. 안내한 뒤 새로 동의했으면 새 동의부터 센다")
    void countsFromTheLatest() {
        Instant notified = at(2028, 3, 1, 10);
        assertThat(MarketingReconfirmation.isDue(AGREED, Optional.of(notified), at(2030, 2, 28, 10))).isFalse();
        assertThat(MarketingReconfirmation.isDue(AGREED, Optional.of(notified), at(2030, 3, 1, 10))).isTrue();
        assertThat(MarketingReconfirmation.isDue(at(2029, 1, 1, 10), Optional.of(notified), at(2030, 3, 1, 10))).isFalse();
    }

    private static Instant at(int year, int month, int day, int hour) {
        return KoreanTime.toInstant(LocalDateTime.of(year, month, day, hour, 0));
    }
}
