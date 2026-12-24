package com.ticketon.application.admin.service;

import com.ticketon.application.event.port.out.EventReportRepository;
import com.ticketon.application.eventchange.service.AfterCommitExecution;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.event.EventReport;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 한 행사의 기다리는 신고를 함께 닫고 신고자에게 결과 한 줄을 보낸다(docs/01 "신고"). 관리자가 그 행사에 조치하면 신고도 "조치했습니다"로 닫힌다 — 무엇을
 * 조치했는지는 신고자에게 알리지 않는다.
 */
@Component
class EventReportCloser {

    private final EventReportRepository reportRepository;
    private final AfterCommitExecution afterCommitExecution;
    private final SendNotificationUseCase sendNotificationUseCase;

    EventReportCloser(EventReportRepository reportRepository, AfterCommitExecution afterCommitExecution,
            SendNotificationUseCase sendNotificationUseCase) {
        this.reportRepository = reportRepository;
        this.afterCommitExecution = afterCommitExecution;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    /** @return 닫은 신고 수. 기다리는 신고가 없으면 0 */
    int close(long eventId, String eventTitle, EventReportStatus result, Instant now) {
        List<EventReport> pending = reportRepository.findPendingForUpdate(eventId);
        pending.forEach(report -> {
            report.close(result, now);
            reportRepository.update(report);
        });
        if (!pending.isEmpty()) {
            String task = "신고 처리 결과 알림 · 행사 " + eventId;
            List<Long> reporters = pending.stream().map(EventReport::audienceAccountId).distinct().toList();
            afterCommitExecution.run(task, () -> AfterCommitExecution.forEach(task, reporters,
                    reporter -> sendNotificationUseCase.send(noticeOf(reporter, eventTitle, result))));
        }
        return pending.size();
    }

    private static SendNotificationCommand noticeOf(long audienceAccountId, String eventTitle, EventReportStatus result) {
        return new SendNotificationCommand(NotificationRecipient.audience(audienceAccountId), NotificationKind.REPORT_RESOLVED,
                new NotificationContent("'%s' 신고 처리 결과".formatted(eventTitle), "신고하신 '%s' 행사를 확인했습니다. 처리 결과: %s.\n".formatted(eventTitle, result.label())));
    }
}
