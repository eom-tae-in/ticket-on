package com.ticketon.domain.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.domain.error.RuleViolationException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("예매 대신 취소 문의")
class CancellationInquiryTest {

    private static final Instant BOOKED = Instant.parse("2027-03-01T05:00:00Z");
    private static final Instant INQUIRED = Instant.parse("2027-03-11T14:55:00Z");
    private static final Instant NOW = Instant.parse("2027-03-12T01:00:00Z");

    @Test
    @DisplayName("문의한 시각을 기준 시각으로 가지고 확인을 기다린다")
    void waits() {
        CancellationInquiry inquiry = register(INQUIRED);

        assertThat(inquiry.status()).isEqualTo(CancellationInquiryStatus.WAITING);
        assertThat(inquiry.inquiredAt()).isEqualTo(INQUIRED);
        assertThat(inquiry.registeredAt()).isEqualTo(NOW);
        assertThat(inquiry.closedAt()).isEmpty();
    }

    @Test
    @DisplayName("예매하기 전이나 아직 오지 않은 시각에는 문의했을 수 없다")
    void impossibleTime() {
        assertRefused(BookingErrorCode.CANCELLATION_INQUIRY_TIME_INVALID, () -> register(BOOKED.minusSeconds(1)));
        assertRefused(BookingErrorCode.CANCELLATION_INQUIRY_TIME_INVALID, () -> register(NOW.plusSeconds(1)));
    }

    @Test
    @DisplayName("한 번 취소하거나 반려하면 다시 처리하지 못한다")
    void closedOnce() {
        CancellationInquiry cancelled = register(INQUIRED);
        cancelled.complete(NOW);
        CancellationInquiry rejected = register(INQUIRED);
        rejected.reject("그 시각에 실패한 기록이 없습니다.", NOW);

        assertThat(cancelled.status()).isEqualTo(CancellationInquiryStatus.CANCELLED);
        assertThat(rejected.rejectionReason()).contains("그 시각에 실패한 기록이 없습니다.");
        assertRefused(BookingErrorCode.CANCELLATION_INQUIRY_ALREADY_CLOSED, () -> cancelled.reject("늦은 반려", NOW));
        assertRefused(BookingErrorCode.CANCELLATION_INQUIRY_ALREADY_CLOSED, () -> rejected.complete(NOW.plus(Duration.ofHours(1))));
        assertThat(rejected.closedAt()).contains(NOW);
    }

    @Test
    @DisplayName("오류 내용은 비워 둘 수 없다")
    void description() {
        assertThatIllegalArgumentException().isThrownBy(() -> CancellationInquiry.register(1, INQUIRED, "  ", BOOKED, NOW));
    }

    private static CancellationInquiry register(Instant inquiredAt) {
        return CancellationInquiry.register(1, inquiredAt, "취소를 눌렀는데 오류가 났습니다.", BOOKED, NOW);
    }

    private static void assertRefused(BookingErrorCode errorCode, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(action)
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(errorCode));
    }
}
