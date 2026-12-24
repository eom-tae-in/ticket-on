package com.ticketon.application.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.ticketon.application.admin.port.in.AdminWorkQueueResult;
import com.ticketon.application.admin.query.AdminWorkKind;
import com.ticketon.application.admin.query.PendingAdminWork;
import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.common.HolidayCalendar;
import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("관리자 처리 목록 유스케이스 — 주최자 신청은 심사 목표일(영업일 3일)이 다가오면 강조, 소유자 변경은 강조하지 않음")
class GetAdminWorkQueueServiceTest {

    private final FakeAdminWorkQueueQueryPort queryPort = new FakeAdminWorkQueueQueryPort();
    private final MutableClock clock = MutableClock.at(LocalDateTime.of(2026, 10, 19, 9, 0));

    private final GetAdminWorkQueueService service = new GetAdminWorkQueueService(queryPort,
            new BusinessDayCalculator(HolidayCalendar.none()), clock);

    @Test
    @DisplayName("처리할 요청이 없으면 빈 목록이다")
    void emptyQueue() {
        assertThat(service.getWorkQueue().items()).isEmpty();
    }

    @Test
    @DisplayName("2026-10-19(월) 기준 — 목표일이 오늘(14일 제출)·내일(15일 제출)이면 강조하고, 모레(16일 제출)면 아직이다. 목표일도 함께 나온다")
    void highlightsApplicationsNearReviewTarget() {
        queryPort.add(application(1, "극단 봄날", LocalDateTime.of(2026, 10, 14, 11, 0)));
        queryPort.add(application(2, "극단 열두달", LocalDateTime.of(2026, 10, 15, 10, 0)));
        queryPort.add(application(3, "늦여름", LocalDateTime.of(2026, 10, 16, 18, 0)));

        AdminWorkQueueResult result = service.getWorkQueue();

        assertThat(result.items()).containsExactly(
                item(1, "극단 봄날", LocalDateTime.of(2026, 10, 14, 11, 0), LocalDate.of(2026, 10, 19), true),
                item(2, "극단 열두달", LocalDateTime.of(2026, 10, 15, 10, 0), LocalDate.of(2026, 10, 20), true),
                item(3, "늦여름", LocalDateTime.of(2026, 10, 16, 18, 0), LocalDate.of(2026, 10, 21), false));
    }

    @Test
    @DisplayName("오늘은 한국 날짜로 본다 — 10-19 23:30(한국)은 아직 19일이라 16일 제출 신청(목표일 21일)은 강조하지 않는다")
    void todayIsKoreanDate() {
        clock.moveTo(LocalDateTime.of(2026, 10, 19, 23, 30));
        queryPort.add(application(3, "늦여름", LocalDateTime.of(2026, 10, 16, 18, 0)));

        assertThat(service.getWorkQueue().items()).singleElement()
                .satisfies(item -> assertThat(item.highlighted()).isFalse());
        assertThat(KoreanTime.toDate(clock.instant())).isEqualTo(LocalDate.of(2026, 10, 19));
    }

    @Test
    @DisplayName("목표일이 지난 신청도 강조한다")
    void overdueIsHighlighted() {
        clock.moveTo(LocalDateTime.of(2026, 11, 2, 9, 0));
        queryPort.add(application(2, "극단 열두달", LocalDateTime.of(2026, 10, 15, 10, 0)));

        assertThat(service.getWorkQueue().items()).singleElement()
                .satisfies(item -> assertThat(item.highlighted()).isTrue());
    }

    @Test
    @DisplayName("소유자 변경은 기한이 없어 오래돼도 강조하지 않는다")
    void ownershipChangeIsNotHighlighted() {
        Instant transferredAt = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 1, 10, 0));
        queryPort.add(new PendingAdminWork(AdminWorkKind.OWNERSHIP_CHANGE, 9, "극단 열두달 · 조용한고래 → 푸른바람",
                transferredAt));

        assertThat(service.getWorkQueue().items()).containsExactly(new AdminWorkQueueResult.Item(
                AdminWorkKind.OWNERSHIP_CHANGE, 9, "극단 열두달 · 조용한고래 → 푸른바람", transferredAt, null, false));
    }

    @Test
    @DisplayName("소유자 이전 신청은 문서에 정한 처리 기한이 없어 오래돼도 강조하지 않는다")
    void ownershipClaimIsNotHighlighted() {
        Instant submittedAt = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 1, 10, 0));
        queryPort.add(new PendingAdminWork(AdminWorkKind.OWNERSHIP_CLAIM, 4, "극단 열두달 · 푸른바람", submittedAt));

        assertThat(service.getWorkQueue().items()).containsExactly(new AdminWorkQueueResult.Item(
                AdminWorkKind.OWNERSHIP_CLAIM, 4, "극단 열두달 · 푸른바람", submittedAt, null, false));
    }

    @Test
    @DisplayName("주최자명 변경은 이미 바뀐 일을 사후 확인하는 것이라 기한이 없어 오래돼도 강조하지 않는다")
    void organizerNameChangeIsNotHighlighted() {
        Instant changedAt = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 1, 10, 0));
        queryPort.add(new PendingAdminWork(AdminWorkKind.ORGANIZER_NAME_CHANGE, 5, "극단 열두달 → 열두달 프로젝트",
                changedAt));

        assertThat(service.getWorkQueue().items()).containsExactly(new AdminWorkQueueResult.Item(
                AdminWorkKind.ORGANIZER_NAME_CHANGE, 5, "극단 열두달 → 열두달 프로젝트", changedAt, null, false));
    }

    @Test
    @DisplayName("정산 계좌 · 사업자 정보 변경 확인은 문서에 정한 처리 기한이 없어 오래돼도 강조하지 않는다 — 확인 중에는 기존 값이 쓰인다")
    void organizerChangeRequestIsNotHighlighted() {
        Instant requestedAt = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 1, 10, 0));
        queryPort.add(new PendingAdminWork(AdminWorkKind.ORGANIZER_CHANGE_REQUEST, 8, "늦여름 · 정산 계좌 변경", requestedAt));

        assertThat(service.getWorkQueue().items()).containsExactly(new AdminWorkQueueResult.Item(
                AdminWorkKind.ORGANIZER_CHANGE_REQUEST, 8, "늦여름 · 정산 계좌 변경", requestedAt, null, false));
    }

    @Test
    @DisplayName("QR 재발행은 다음 관람일이 기한이고, 관람일까지 3일 남았을 때부터 강조한다")
    void qrReissueHighlightedBeforeViewingDate() {
        Instant requestedAt = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 1, 10, 0));
        LocalDate today = KoreanTime.toDate(clock.instant());
        queryPort.add(new PendingAdminWork(AdminWorkKind.QR_REISSUE, 1, "여름의 끝 · 예매 ...0091", requestedAt,
                List.of(today.minusDays(1), today.plusDays(3))));
        queryPort.add(new PendingAdminWork(AdminWorkKind.QR_REISSUE, 2, "여름의 끝 · 예매 ...0092", requestedAt, List.of(today.plusDays(4))));

        assertThat(service.getWorkQueue().items()).extracting(AdminWorkQueueResult.Item::dueDate, AdminWorkQueueResult.Item::highlighted)
                .containsExactly(tuple(today.plusDays(3), true), tuple(today.plusDays(4), false));
    }

    private static PendingAdminWork application(long applicationId, String name, LocalDateTime submittedAtKorea) {
        return new PendingAdminWork(AdminWorkKind.ORGANIZER_APPLICATION, applicationId, name,
                KoreanTime.toInstant(submittedAtKorea));
    }

    private static AdminWorkQueueResult.Item item(long applicationId, String name, LocalDateTime submittedAtKorea,
            LocalDate dueDate, boolean highlighted) {
        Instant submittedAt = KoreanTime.toInstant(submittedAtKorea);
        return new AdminWorkQueueResult.Item(AdminWorkKind.ORGANIZER_APPLICATION, applicationId, name, submittedAt,
                dueDate, highlighted);
    }
}
