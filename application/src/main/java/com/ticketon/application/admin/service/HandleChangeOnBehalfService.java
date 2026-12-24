package com.ticketon.application.admin.service;

import com.ticketon.application.admin.port.in.HandleChangeOnBehalfUseCase;
import com.ticketon.application.admin.service.AdminEventEditing.Target;
import com.ticketon.application.eventchange.port.in.AnnouncePerformerChangeOnBehalfUseCase;
import com.ticketon.application.eventchange.port.in.DelayImpactResult;
import com.ticketon.application.eventchange.port.in.DelayRefundResult;
import com.ticketon.application.eventchange.port.in.HandlePerformanceDelayOnBehalfUseCase;
import com.ticketon.application.eventchange.port.in.PerformerChangeAnnouncedResult;
import com.ticketon.application.eventchange.port.in.PerformerChangePreviewResult;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.event.SessionPerformers;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 대신 처리 — 행사 줄을 잠근 뒤 {@code eventchange}의 처리를 같은 트랜잭션에서 부른다. */
@Service
public class HandleChangeOnBehalfService implements HandleChangeOnBehalfUseCase {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("M월 d일(E)", Locale.KOREAN);

    private final AdminEventEditing editing;
    private final HandlePerformanceDelayOnBehalfUseCase performanceDelay;
    private final AnnouncePerformerChangeOnBehalfUseCase performerChange;
    private final EventReportCloser reportCloser;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;

    HandleChangeOnBehalfService(AdminEventEditing editing, HandlePerformanceDelayOnBehalfUseCase performanceDelay,
            AnnouncePerformerChangeOnBehalfUseCase performerChange, EventReportCloser reportCloser, AdminOperationRecorder operationRecorder,
            SendNotificationUseCase sendNotificationUseCase) {
        this.editing = editing;
        this.performanceDelay = performanceDelay;
        this.performerChange = performerChange;
        this.reportCloser = reportCloser;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DelayImpactResult previewDelay(AccountRef admin, long eventId, long sessionId) {
        editing.permitted(admin, AdminAction.HANDLE_PERFORMANCE_DELAY_ON_BEHALF);
        return performanceDelay.previewOnBehalf(eventId, sessionId);
    }

    @Override
    @Transactional
    public DelayRefundResult handleDelay(AccountRef admin, long eventId, long sessionId, Instant actualStart) {
        Target target = editing.lock(admin, AdminAction.HANDLE_PERFORMANCE_DELAY_ON_BEHALF, eventId);
        DelayRefundResult result = performanceDelay.handleOnBehalf(eventId, sessionId, actualStart);
        String session = dateOf(target, sessionId);
        operationRecorder.record(AdminOperationRecord.performanceDelayHandled(target.admin(), eventId, target.title() + " · " + session,
                result.tickets(), target.now()));
        finish(target, "공연 지연을 대신 처리했습니다", """
                '%s' %s 공연이 늦게 시작한 것을 관리자가 확인해 대신 처리했습니다.
                입장한 관객에게 입장료의 10%%를 돌려드렸습니다. %d장, %,d원입니다. 정산할 때 빠집니다.
                """.formatted(target.title(), session, result.tickets(), result.refundAmount()));
        return result;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PerformerChangePreviewResult previewPerformerChange(AccountRef admin, long eventId, long sessionId) {
        editing.permitted(admin, AdminAction.HANDLE_PERFORMER_CHANGE_ON_BEHALF);
        return performerChange.previewOnBehalf(eventId, sessionId);
    }

    @Override
    @Transactional
    public PerformerChangeAnnouncedResult announcePerformerChange(AccountRef admin, long eventId, long sessionId, String description,
            Optional<SessionPerformers> performers) {
        Target target = editing.lock(admin, AdminAction.HANDLE_PERFORMER_CHANGE_ON_BEHALF, eventId);
        PerformerChangeAnnouncedResult result = performerChange.announceOnBehalf(eventId, sessionId, description, performers);
        String session = dateOf(target, sessionId);
        operationRecorder.record(AdminOperationRecord.performerChangeAnnounced(target.admin(), eventId, target.title() + " · " + session,
                description, target.now()));
        finish(target, "출연자 변경을 대신 알렸습니다", """
                '%s' %s 회차의 출연자가 바뀐 것을 관리자가 확인해 대신 알렸습니다.
                바뀐 내용: %s

                이미 예매한 관객은 공연 시작 전까지 공제 없이 취소하고 10%%를 배상받을 수 있습니다. 공연은 예정대로 진행하시면 됩니다.
                """.formatted(target.title(), session, description.strip()));
        return result;
    }

    private void finish(Target target, String title, String body) {
        reportCloser.close(target.eventId(), target.title(), EventReportStatus.ACTION_TAKEN, target.now());
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.organizer(target.event().organizerId()),
                NotificationKind.HANDLED_BY_ADMIN_ON_BEHALF, new NotificationContent("'%s' %s".formatted(target.title(), title), body)));
    }

    /** "5월 8일(토)". */
    private static String dateOf(Target target, long sessionId) {
        LocalDate date = target.schedule().orElseThrow().dateOf(sessionId).date();
        return DATE.format(date);
    }
}
