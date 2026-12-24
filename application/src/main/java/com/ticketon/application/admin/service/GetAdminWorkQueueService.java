package com.ticketon.application.admin.service;

import com.ticketon.application.admin.port.in.AdminWorkQueueResult;
import com.ticketon.application.admin.port.in.GetAdminWorkQueueUseCase;
import com.ticketon.application.admin.port.out.AdminWorkQueueQueryPort;
import com.ticketon.application.admin.query.AdminWorkKind;
import com.ticketon.application.admin.query.PendingAdminWork;
import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventReportDeadline;
import com.ticketon.domain.eventchange.EventChangeDeadline;
import com.ticketon.domain.organizer.OrganizerReviewDeadline;
import com.ticketon.domain.settlement.SettlementDeadline;
import com.ticketon.domain.ticket.QrReissueDeadline;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 처리 목록 조회 — 조회 포트가 모은 요청에 처리 기한과 강조 여부를 붙인다. 강조 기준은 종류마다 다르고, 기준 판단은 도메인이 한다.
 * <ul>
 *   <li>주최자 신청 — 심사 목표일이 다가왔는지({@link OrganizerReviewDeadline#isApproaching}). 목표일은 제출한 날부터 영업일 3일이다.</li>
 *   <li>소유자 변경 — 강조하지 않는다. 이미 바뀐 일을 사후 확인하는 것이라 문서에 정한 기한이 없다.</li>
 *   <li>소유자 이전 신청 — 강조하지 않는다. 문서에 정한 처리 기한이 없다.</li>
 *   <li>주최자명 변경 — 강조하지 않는다. 이미 바뀐 일을 사후 확인하는 것이라 문서에 정한 기한이 없다.</li>
 *   <li>정산 계좌 · 사업자 정보 변경 확인 — 강조하지 않는다. 문서에 정한 처리 기한이 없다(확인 중에는 기존 값이 그대로 쓰인다).</li>
 *   <li>QR 재발행, 예매 대신 취소 문의 — 다음 관람일이 다가왔는지({@link QrReissueDeadline}).</li>
 *   <li>불가항력 확인 — 그 행사의 정산 목표일이 다가왔는지({@link SettlementDeadline}).</li>
 *   <li>연기 · 장소 변경 승인 — 바뀌는 회차의 지금 날짜가 다가왔는지({@link EventChangeDeadline}).</li>
 *   <li>신고 — 다음 관람일이 다가왔는지({@link EventReportDeadline}).</li>
 *   <li>수정 요청 — 기한이 지났는데 고치지 않은 것.</li>
 *   <li>미수금 납부 확인 — 강조하지 않는다. 언제 낼지 문서에 정한 기한이 없고, 다음 정산에서 저절로 빠지기도 한다.</li>
 * </ul>
 * 종류를 더하는 이슈는 강조 기준도 여기 함께 더한다. 오늘은 한국 날짜로 본다.
 */
@Service
public class GetAdminWorkQueueService implements GetAdminWorkQueueUseCase {

    private final AdminWorkQueueQueryPort workQueueQueryPort;
    private final BusinessDayCalculator businessDayCalculator;
    private final Clock clock;

    public GetAdminWorkQueueService(AdminWorkQueueQueryPort workQueueQueryPort,
            BusinessDayCalculator businessDayCalculator, Clock clock) {
        this.workQueueQueryPort = workQueueQueryPort;
        this.businessDayCalculator = businessDayCalculator;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminWorkQueueResult getWorkQueue() {
        LocalDate today = KoreanTime.toDate(clock.instant());
        return new AdminWorkQueueResult(workQueueQueryPort.pendingWork().stream()
                .filter(work -> isAwaitingAdmin(work, today))
                .map(work -> toItem(work, today))
                .toList());
    }

    /** 주최자가 고치기를 기다리는 수정 요청은 기한이 지나야 관리자의 일이다. */
    private static boolean isAwaitingAdmin(PendingAdminWork work, LocalDate today) {
        return work.kind() != AdminWorkKind.EVENT_CORRECTION || work.relatedDates().stream().allMatch(today::isAfter);
    }

    private AdminWorkQueueResult.Item toItem(PendingAdminWork work, LocalDate today) {
        return switch (work.kind()) {
            case ORGANIZER_APPLICATION, ORGANIZER_REOPENING -> {
                OrganizerReviewDeadline deadline = OrganizerReviewDeadline.of(work.receivedAt(), businessDayCalculator);
                yield item(work, deadline.dueDate(), deadline.isApproaching(today, businessDayCalculator));
            }
            case OWNERSHIP_CHANGE, OWNERSHIP_CLAIM, ORGANIZER_NAME_CHANGE, ORGANIZER_CHANGE_REQUEST, RECEIVABLE_PAYMENT,
                    ORGANIZER_INFORMATION_REQUEST ->
                    item(work, null, false);
            case QR_REISSUE, CANCELLATION_INQUIRY -> QrReissueDeadline.of(work.relatedDates(), today)
                    .map(deadline -> item(work, deadline.dueDate(), deadline.isApproaching(today)))
                    .orElseGet(() -> item(work, null, false));
            case FORCE_MAJEURE_REVIEW -> {
                SettlementDeadline deadline = SettlementDeadline.of(work.relatedDates().getFirst(), businessDayCalculator);
                yield item(work, deadline.dueDate(), deadline.isApproaching(today, businessDayCalculator));
            }
            case EVENT_CHANGE_REQUEST -> EventChangeDeadline.of(work.relatedDates(), today)
                    .map(deadline -> item(work, deadline.dueDate(), deadline.isApproaching(today)))
                    .orElseGet(() -> item(work, null, false));
            case EVENT_REPORT -> EventReportDeadline.of(work.relatedDates(), today)
                    .map(deadline -> item(work, deadline.dueDate(), deadline.isApproaching(today)))
                    .orElseGet(() -> item(work, null, false));
            case EVENT_CORRECTION -> work.relatedDates().isEmpty() ? item(work, null, false)
                    : item(work, work.relatedDates().getFirst(), true);
        };
    }

    private static AdminWorkQueueResult.Item item(PendingAdminWork work, LocalDate dueDate, boolean highlighted) {
        return new AdminWorkQueueResult.Item(work.kind(), work.targetId(), work.title(), work.receivedAt(), dueDate,
                highlighted);
    }
}
