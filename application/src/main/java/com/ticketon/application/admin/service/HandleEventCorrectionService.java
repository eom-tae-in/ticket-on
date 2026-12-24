package com.ticketon.application.admin.service;

import com.ticketon.application.admin.port.in.EventCorrectionReviewResult;
import com.ticketon.application.admin.port.in.EventCorrectionReviewResult.Change;
import com.ticketon.application.admin.port.in.HandleEventCorrectionUseCase;
import com.ticketon.application.admin.port.in.RequestEventCorrectionCommand;
import com.ticketon.application.admin.service.AdminEventEditing.Target;
import com.ticketon.application.event.port.out.EventChangeHistoryQueryPort;
import com.ticketon.application.event.port.out.EventCorrectionRequestRepository;
import com.ticketon.application.event.port.out.EventPageTakedownRepository;
import com.ticketon.application.event.port.out.EventPosterStoragePort;
import com.ticketon.application.event.query.EventChangeHistoryEntry;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventChangeHistoryTarget;
import com.ticketon.domain.event.EventCorrectionRequest;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 수정 요청과 확인 — 행사 줄, 요청 줄 순서로 잠근다. */
@Service
public class HandleEventCorrectionService implements HandleEventCorrectionUseCase {

    private static final DateTimeFormatter DUE_DATE = DateTimeFormatter.ofPattern("M월 d일(E)", Locale.KOREAN);

    private final AdminEventEditing editing;
    private final EventCorrectionRequestRepository correctionRepository;
    private final EventReportCloser reportCloser;
    private final EventChangeHistoryQueryPort changeHistoryQueryPort;
    private final EventPosterStoragePort posterStorage;
    private final EventPageTakedownRepository takedownRepository;
    private final OrganizerRepository organizerRepository;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;

    HandleEventCorrectionService(AdminEventEditing editing, EventCorrectionRequestRepository correctionRepository,
            EventReportCloser reportCloser, EventChangeHistoryQueryPort changeHistoryQueryPort, EventPosterStoragePort posterStorage,
            EventPageTakedownRepository takedownRepository, OrganizerRepository organizerRepository, AdminOperationRecorder operationRecorder,
            SendNotificationUseCase sendNotificationUseCase) {
        this.editing = editing;
        this.correctionRepository = correctionRepository;
        this.reportCloser = reportCloser;
        this.changeHistoryQueryPort = changeHistoryQueryPort;
        this.posterStorage = posterStorage;
        this.takedownRepository = takedownRepository;
        this.organizerRepository = organizerRepository;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @Override
    @Transactional
    public void request(RequestEventCorrectionCommand command) {
        Target target = editing.lock(command.admin(), AdminAction.HANDLE_EVENT_REPORT, command.eventId());
        send(target, command.target(), command.content(),
                command.dueDate().orElseGet(() -> EventCorrectionRequest.defaultDueDate(target.now())));
        reportCloser.close(target.eventId(), target.title(), EventReportStatus.ACTION_TAKEN, target.now());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventCorrectionReviewResult get(AccountRef admin, long correctionId) {
        EventCorrectionRequest correction = correctionRepository.findById(correctionId).orElseThrow(() -> notFound(correctionId));
        Target target = editing.read(admin, AdminAction.HANDLE_EVENT_REPORT, correction.eventId());
        long organizerId = target.event().organizerId();
        return new EventCorrectionReviewResult(correction, target.title(), target.event().publicAddress().value(), organizerId,
                organizerRepository.findById(organizerId).orElseThrow().name().value(), correction.isOverdue(KoreanTime.toDate(target.now())),
                takedownRepository.findActive(correction.eventId()).isPresent(), changesSince(correction));
    }

    @Override
    @Transactional
    public void confirm(AccountRef admin, long correctionId) {
        Target target = lockEventOf(admin, correctionId);
        EventCorrectionRequest correction = correctionRepository.findByIdForUpdate(correctionId).orElseThrow();
        correction.confirm(target.now());
        correctionRepository.update(correction);
        operationRecorder.record(AdminOperationRecord.eventCorrectionConfirmed(target.admin(), target.title(), correction, target.now()));
    }

    @Override
    @Transactional
    public void requestAgain(AccountRef admin, long correctionId, String content) {
        Target target = lockEventOf(admin, correctionId);
        EventCorrectionRequest correction = correctionRepository.findByIdForUpdate(correctionId).orElseThrow();
        correction.endToRequestAgain(target.now());
        correctionRepository.update(correction);
        send(target, correction.target(), content, EventCorrectionRequest.defaultDueDate(target.now()));
    }

    private Target lockEventOf(AccountRef admin, long correctionId) {
        long eventId = correctionRepository.findById(correctionId).orElseThrow(() -> notFound(correctionId)).eventId();
        return editing.lock(admin, AdminAction.HANDLE_EVENT_REPORT, eventId);
    }

    private static NotFoundException notFound(long correctionId) {
        return new NotFoundException(EventErrorCode.CORRECTION_NOT_FOUND, "수정 요청 " + correctionId);
    }

    private void send(Target target, EventChangeHistoryTarget correctionTarget, String content, LocalDate dueDate) {
        EventCorrectionRequest request = correctionRepository.add(EventCorrectionRequest.request(target.eventId(), target.status(),
                correctionTarget, content, dueDate, target.now()));
        operationRecorder.record(AdminOperationRecord.eventCorrectionRequested(target.admin(), target.title(), request));
        String due = DUE_DATE.format(dueDate);
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.organizer(target.event().organizerId()),
                NotificationKind.CORRECTION_REQUESTED, new NotificationContent("'%s' %s까지 고쳐 주세요".formatted(target.title(), due), """
                        '%s' 행사에 고쳐야 할 내용이 있습니다.
                        고칠 곳: %s
                        요청 내용: %s
                        기한: %s

                        고친 뒤 주최 관리의 그 행사 화면에서 [수정 완료]를 눌러 주세요. 기한까지 고치지 않으면 행사 페이지가 내려갈 수 있습니다.
                        """.formatted(target.title(), correctionTarget.label(), request.content(), due))));
    }

    private List<Change> changesSince(EventCorrectionRequest correction) {
        Map<Long, List<EventChangeHistoryEntry>> bySession = new LinkedHashMap<>();
        changeHistoryQueryPort.findByEventId(correction.eventId()).stream()
                .filter(entry -> entry.target() == correction.target() && !entry.validFrom().isBefore(correction.requestedAt()))
                .forEach(entry -> bySession.computeIfAbsent(entry.sessionId() == null ? 0L : entry.sessionId(), _ -> new ArrayList<>()).add(entry));
        return bySession.values().stream().map(versions -> changeOf(correction.target(), versions.getFirst(), versions.getLast()))
                .filter(change -> !Objects.equals(change.before(), change.after())).toList();
    }

    private Change changeOf(EventChangeHistoryTarget target, EventChangeHistoryEntry first, EventChangeHistoryEntry last) {
        return new Change(first.sessionDate(), first.sessionStartTime(), shown(target, first.previousContent()), shown(target, last.newContent()));
    }

    private String shown(EventChangeHistoryTarget target, String content) {
        return content != null && target == EventChangeHistoryTarget.POSTER ? posterStorage.publicUrlOf(new EventPoster(content)) : content;
    }
}
