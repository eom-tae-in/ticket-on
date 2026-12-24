package com.ticketon.domain.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.error.DomainException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** docs/01 "신고", "수정 요청", "행사 페이지 내리기". 극단 늦여름의 '낭독의 밤'이 신고됐다. */
@DisplayName("신고와 관리자의 조치")
class EventReportTest {

    /** 2027-03-11 23:30 한국 시각 — 날짜는 한국 날짜로 센다. */
    private static final Instant NOW = Instant.parse("2027-03-11T14:30:00Z");
    private static final LocalDate MARCH_11 = LocalDate.of(2027, 3, 11);

    @Test
    @DisplayName("신고는 결과를 정해 한 번만 닫는다")
    void closeOnce() {
        EventReport report = EventReport.receive(12, 7, EventReportReason.PERFORMER_CHANGE, "  ", NOW);
        assertThat(report.content()).as("빈 글은 적지 않은 것이다").isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> report.close(EventReportStatus.RECEIVED, NOW));

        report.close(EventReportStatus.ACTION_TAKEN, NOW);

        assertThat(report.closedAt()).contains(NOW);
        assertRejected(() -> report.close(EventReportStatus.NO_PROBLEM_FOUND, NOW), EventErrorCode.EVENT_REPORT_ALREADY_CLOSED);
    }

    @Test
    @DisplayName("신고는 다음 관람일 3일 전부터 임박이고, 관람일이 모두 지났으면 기한이 없다")
    void deadline() {
        List<LocalDate> dates = List.of(MARCH_11.minusDays(1), MARCH_11.plusDays(4), MARCH_11.plusDays(9));

        EventReportDeadline deadline = EventReportDeadline.of(dates, MARCH_11).orElseThrow();

        assertThat(deadline.dueDate()).isEqualTo(MARCH_11.plusDays(4));
        assertThat(deadline.isApproaching(MARCH_11)).isFalse();
        assertThat(deadline.isApproaching(MARCH_11.plusDays(1))).isTrue();
        assertThat(EventReportDeadline.of(dates, MARCH_11.plusDays(10))).isEmpty();
    }

    @Test
    @DisplayName("수정 요청은 기본 3일이고, 기한 날까지는 지나지 않은 것이다. 고치면 기한이 지나도 늦은 것이 아니다")
    void correctionDue() {
        LocalDate due = EventCorrectionRequest.defaultDueDate(NOW);
        assertThat(due).isEqualTo(LocalDate.of(2027, 3, 14));
        EventCorrectionRequest correction = requested(EventStatus.ON_SALE, due);

        assertThat(correction.isOverdue(due)).isFalse();
        assertThat(correction.isOverdue(due.plusDays(1))).isTrue();
        correction.fix(NOW);
        assertThat(correction.isOverdue(due.plusDays(1))).isFalse();
        assertRejected(() -> correction.fix(NOW), EventErrorCode.CORRECTION_NOT_AWAITED);
        assertRejected(() -> requested(EventStatus.ON_SALE, MARCH_11.minusDays(1)), EventErrorCode.CORRECTION_DUE_DATE_IN_PAST);
    }

    @Test
    @DisplayName("주최자가 누르지 않았어도 고쳐져 있으면 끝낼 수 있고, 끝난 요청은 다시 끝내지 못한다")
    void confirm() {
        EventCorrectionRequest correction = requested(EventStatus.SALES_PAUSED, MARCH_11);

        correction.confirm(NOW);

        assertThat(correction.status()).isEqualTo(EventCorrectionStatus.CONFIRMED);
        assertRejected(() -> correction.endToRequestAgain(NOW), EventErrorCode.CORRECTION_ALREADY_CLOSED);
        assertRejected(() -> correction.fix(NOW), EventErrorCode.CORRECTION_NOT_AWAITED);
    }

    @ParameterizedTest
    @EnumSource(value = EventStatus.class, names = {"DRAFT", "SALES_CLOSED", "ENDED", "SETTLED", "CANCELLED"})
    @DisplayName("주최자가 고칠 수 없는 행사에는 수정을 요청하지 않는다")
    void notCorrectable(EventStatus status) {
        assertRejected(() -> requested(status, MARCH_11), EventErrorCode.CORRECTION_NOT_POSSIBLE);
    }

    @Test
    @DisplayName("공개한 행사의 페이지는 끝난 뒤에도 내릴 수 있지만 작성 중이면 내릴 것이 없다")
    void takedown() {
        EventPageTakedown takedown = EventPageTakedown.takeDown(12, EventStatus.ENDED, " 전화번호 노출 ", NOW);

        assertThat(takedown.reason()).isEqualTo("전화번호 노출");
        takedown.putBack(NOW.plusSeconds(60));
        assertThat(takedown.restoredAt()).contains(NOW.plusSeconds(60));
        assertRejected(() -> EventPageTakedown.takeDown(12, EventStatus.DRAFT, "사유", NOW), EventErrorCode.EVENT_PAGE_NOT_PUBLISHED);
    }

    private static EventCorrectionRequest requested(EventStatus status, LocalDate due) {
        return EventCorrectionRequest.request(12, status, EventChangeHistoryTarget.INTRODUCTION, "전화번호를 지워 주세요.", due, NOW);
    }

    private static void assertRejected(ThrowingCallable call, EventErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(DomainException.class,
                exception -> assertThat(exception.errorCode()).isEqualTo(expected));
    }
}
