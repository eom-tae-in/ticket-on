package com.ticketon.application.admin.service;

import com.ticketon.application.admin.port.in.ManageEventPageUseCase;
import com.ticketon.application.admin.service.AdminEventEditing.Target;
import com.ticketon.application.event.port.out.EventAudiencePort;
import com.ticketon.application.event.port.out.EventPageTakedownRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.eventchange.service.AfterCommitExecution;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPageTakedown;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.SalesPauseCause;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 행사 페이지 내리기와 다시 올리기 — 행사 줄을 잠그고, 판매 중단은 {@link com.ticketon.domain.event.Event#holdSales}가 정한다. */
@Service
public class ManageEventPageService implements ManageEventPageUseCase {

    private final AdminEventEditing editing;
    private final EventRepository eventRepository;
    private final EventPageTakedownRepository takedownRepository;
    private final EventAudiencePort eventAudiencePort;
    private final EventReportCloser reportCloser;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final AfterCommitExecution afterCommitExecution;

    ManageEventPageService(AdminEventEditing editing, EventRepository eventRepository, EventPageTakedownRepository takedownRepository,
            EventAudiencePort eventAudiencePort, EventReportCloser reportCloser, AdminOperationRecorder operationRecorder,
            SendNotificationUseCase sendNotificationUseCase, AfterCommitExecution afterCommitExecution) {
        this.editing = editing;
        this.eventRepository = eventRepository;
        this.takedownRepository = takedownRepository;
        this.eventAudiencePort = eventAudiencePort;
        this.reportCloser = reportCloser;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.afterCommitExecution = afterCommitExecution;
    }

    @Override
    @Transactional
    public void takeDown(AccountRef admin, long eventId, String reason) {
        Target target = editing.lock(admin, AdminAction.TAKE_DOWN_EVENT_PAGE, eventId);
        EventPageTakedown takedown = EventPageTakedown.takeDown(eventId, target.event().status(), reason, target.now());
        if (takedownRepository.findActive(eventId).isPresent()) {
            throw new RuleViolationException(EventErrorCode.EVENT_PAGE_ALREADY_TAKEN_DOWN, "행사 " + eventId);
        }
        takedownRepository.add(takedown);
        target.event().holdSales(SalesPauseCause.ADMIN_PAGE_TAKEDOWN, target.admin().id(), target.schedule().orElseThrow(), target.now());
        eventRepository.save(target.event());
        reportCloser.close(eventId, target.title(), EventReportStatus.ACTION_TAKEN, target.now());
        operationRecorder.record(AdminOperationRecord.eventPageTakenDown(target.admin(), target.title(), takedown));
        notifyOrganizer(target, NotificationKind.EVENT_PAGE_TAKEN_DOWN_BY_ADMIN, "'%s' 행사 페이지를 내렸습니다", """
                '%s' 행사 페이지를 운영 정책에 따라 비공개로 돌렸습니다.
                사유: %s

                새 예매는 멈추고, 이미 판 표는 그대로 유효합니다. 공연은 예정대로 진행하시면 됩니다.
                다시 올리려면 문의해 주세요.
                """.formatted(target.title(), takedown.reason()));
        notifyBookers(target);
    }

    @Override
    @Transactional
    public void restore(AccountRef admin, long eventId) {
        Target target = editing.lock(admin, AdminAction.RESTORE_EVENT_PAGE, eventId);
        EventPageTakedown takedown = takedownRepository.findActive(eventId)
                .orElseThrow(() -> new RuleViolationException(EventErrorCode.EVENT_PAGE_NOT_TAKEN_DOWN, "행사 " + eventId));
        takedown.putBack(target.now());
        takedownRepository.update(takedown);
        target.event().releaseSalesHold(SalesPauseCause.ADMIN_PAGE_TAKEDOWN, target.now());
        eventRepository.save(target.event());
        operationRecorder.record(AdminOperationRecord.eventPageRestored(target.admin(), eventId, target.title(), target.now()));
        boolean resumable = target.status() == EventStatus.SALES_PAUSED && target.event().activeSalesHolds().isEmpty();
        notifyOrganizer(target, NotificationKind.EVENT_PAGE_RESTORED_BY_ADMIN, "'%s' 행사 페이지를 다시 올렸습니다",
                "'%s' 행사 페이지를 다시 공개했습니다.\n".formatted(target.title())
                        + (resumable ? "판매는 멈춘 그대로입니다. 판매를 재개할 수 있습니다. 주최 관리의 그 행사 화면에서 재개해 주세요.\n" : ""));
    }

    private void notifyOrganizer(Target target, NotificationKind kind, String title, String body) {
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.organizer(target.event().organizerId()), kind,
                new NotificationContent(title.formatted(target.title()), body)));
    }

    /** 공연이 남아 있을 때만 알린다 — 공연에 가도 되는지 걱정할 사람이다. */
    private void notifyBookers(Target target) {
        if (target.schedule().orElseThrow().unstartedSessions(target.now()).isEmpty()) {
            return;
        }
        List<Long> bookers = eventAudiencePort.findAudienceWithTickets(target.eventId());
        NotificationContent content = new NotificationContent("'%s' 예매는 그대로 유효합니다".formatted(target.title()), """
                '%s' 행사 페이지가 운영 정책에 따라 비공개 처리되었습니다.
                예매는 그대로 유효합니다. 공연은 예정대로 열리고, 내 티켓의 QR로 입장하실 수 있습니다.
                """.formatted(target.title()));
        String task = "행사 페이지 내리기 알림 · 행사 " + target.eventId();
        afterCommitExecution.run(task, () -> AfterCommitExecution.forEach(task, bookers, booker -> sendNotificationUseCase.send(
                new SendNotificationCommand(NotificationRecipient.audience(booker), NotificationKind.EVENT_PAGE_TAKEN_DOWN, content))));
    }
}
