package com.ticketon.application.eventchange.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.PerformerChangeRepository;
import com.ticketon.application.event.service.EventChangeHistoryRecorder;
import com.ticketon.application.eventchange.port.in.AnnouncePerformerChangeCommand;
import com.ticketon.application.eventchange.port.in.AnnouncePerformerChangeOnBehalfUseCase;
import com.ticketon.application.eventchange.port.in.AnnouncePerformerChangeUseCase;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.PerformerChangeAnnouncedResult;
import com.ticketon.application.eventchange.port.in.PerformerChangePreviewResult;
import com.ticketon.application.eventchange.service.AffectedTickets.Affected;
import com.ticketon.application.eventchange.service.AffectedTickets.Booker;
import com.ticketon.application.eventchange.service.ChangeNoticeSender.ChangeNotice;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventChangeHistory;
import com.ticketon.domain.event.EventChangeHistoryVersion;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.event.SessionPerformers;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.eventchange.PerformerChangeDeadline;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 출연자 변경 알림 — 행사 줄 → 회차 줄 → 예매 건 줄 → 티켓 줄 순서로 잠근다. 알린 때에 이미 산 표가 모두 대상이다. 뒤에 산 사람은 알고 산 것이다.
 */
@Service
public class AnnouncePerformerChangeService implements AnnouncePerformerChangeUseCase, AnnouncePerformerChangeOnBehalfUseCase {

    private final EventChangeEditing editing;
    private final AffectedTickets affectedTickets;
    private final ChangeNoticeSender noticeSender;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final PerformerChangeRepository performerChangeRepository;
    private final EventChangeHistoryRecorder historyRecorder;
    private final WebAddress webAddress;

    AnnouncePerformerChangeService(EventChangeEditing editing, AffectedTickets affectedTickets, ChangeNoticeSender noticeSender,
            EventRepository eventRepository, EventScheduleRepository scheduleRepository, PerformerChangeRepository performerChangeRepository,
            EventChangeHistoryRecorder historyRecorder, WebAddress webAddress) {
        this.editing = editing;
        this.affectedTickets = affectedTickets;
        this.noticeSender = noticeSender;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.performerChangeRepository = performerChangeRepository;
        this.historyRecorder = historyRecorder;
        this.webAddress = webAddress;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PerformerChangePreviewResult preview(EventSessionQuery query) {
        return preview(editing.read(query.actingStaff(), query.eventId(), StaffAction.NOTIFY_PERFORMER_CHANGE), query.sessionId());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PerformerChangePreviewResult previewOnBehalf(long eventId, long sessionId) {
        return preview(editing.readForAdmin(eventId), sessionId);
    }

    private PerformerChangePreviewResult preview(Target target, long sessionId) {
        PerformerChangeDeadline deadline = PerformerChangeDeadline.of(target.schedule(), sessionId);
        deadline.requireOpen(target.now());
        Affected affected = affectedTickets.read(Set.of(sessionId));
        return new PerformerChangePreviewResult(EventChangeText.dayOf(target.schedule(), sessionId),
                EventChangeText.startOf(target.schedule(), sessionId),
                target.schedule().session(sessionId).performers().map(SessionPerformers::value).orElse(null), deadline.closesAt(),
                affected.bookers().size(), affected.ticketCount(), affected.bundleCount(), affected.invitationIds().size());
    }

    @Override
    @Transactional
    public PerformerChangeAnnouncedResult announce(AnnouncePerformerChangeCommand command) {
        return announce(editing.lock(command.actingStaff(), command.eventId(), StaffAction.NOTIFY_PERFORMER_CHANGE), command.sessionId(),
                command.description(), command.performers());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PerformerChangeAnnouncedResult announceOnBehalf(long eventId, long sessionId, String description, Optional<SessionPerformers> performers) {
        return announce(editing.lockForAdmin(eventId), sessionId, description, performers);
    }

    private PerformerChangeAnnouncedResult announce(Target target, long sessionId, String description, Optional<SessionPerformers> performers) {
        PerformerChangeDeadline.of(target.schedule(), sessionId).requireOpen(target.now());
        scheduleRepository.lockForChange(Set.of(sessionId));
        Affected affected = affectedTickets.exempt(Set.of(sessionId), DeductionExemptionCause.PERFORMER_CHANGE);
        PerformerChange change = new PerformerChange(sessionId, description, target.now());
        performerChangeRepository.add(target.eventId(), change);
        changePerformers(target, sessionId, performers);
        String session = EventChangeText.shortDateOf(target.schedule(), sessionId);
        editing.record(target, "출연자 변경 알림: %s (%s)".formatted(session, change.description()));
        noticeSender.start(affected, noticeOf(target, session, change));
        return new PerformerChangeAnnouncedResult(affected.bookers().size(), affected.ticketCount(), affected.invitationIds().size());
    }

    /** 출연 칸이 있으면 바뀐 내용으로 고치고, 이력에 알렸다고 남긴다. */
    private void changePerformers(Target target, long sessionId, Optional<SessionPerformers> changed) {
        Optional<SessionPerformers> before = target.schedule().session(sessionId).performers();
        if (before.isEmpty() && changed.isEmpty()) {
            return;
        }
        SessionPerformers after = changed.orElseThrow(
                () -> new RuleViolationException(EventChangeErrorCode.CHANGED_PERFORMERS_REQUIRED, "회차 " + sessionId));
        if (!target.event().changeSessionPerformers(target.schedule(), sessionId, after, target.now())) {
            return;
        }
        scheduleRepository.save(target.schedule(), target.now());
        eventRepository.save(target.event());
        List<EventChangeHistoryVersion> versions = EventChangeHistory.performersVersion(target.event(), target.schedule(), sessionId, before)
                .stream().toList();
        target.staff().ifPresentOrElse(staff -> historyRecorder.record(staff, target.eventId(), versions, true, target.now()),
                () -> historyRecorder.recordByAdmin(target.eventId(), versions, target.now()));
    }

    private ChangeNotice noticeOf(Target target, String session, PerformerChange change) {
        String subject = "'%s' %s 출연자가 바뀌었습니다".formatted(target.title(), session);
        String opening = "'%s' %s 회차의 출연자가 바뀌었습니다.\n바뀐 내용: %s\n".formatted(target.title(), session, change.description());
        return new ChangeNotice(NotificationKind.PERFORMER_CHANGED,
                booker -> new NotificationContent(subject, opening + rightsOf(target, booker)),
                new NotificationContent(subject, opening + "\n공연은 그대로 열립니다. 받으신 초대권으로 그대로 입장하실 수 있습니다.\n"),
                session + " 출연자 변경");
    }

    private String rightsOf(Target target, Booker booker) {
        StringBuilder text = new StringBuilder("\n공연은 그대로 열립니다. 그대로 보시려면 하실 일이 없습니다.\n");
        if (booker.hasSingle()) {
            text.append("원하지 않으시면 공연 시작 전(운영 시간 동안 자유롭게 입장하는 행사는 그날 입장 전)까지 공제 없이 취소하실 수 있고, 티켓 금액의 10%를 ")
                    .append("배상해 드립니다.\n취소하기: ").append(webAddress.page("/tickets/events/" + target.event().publicAddress().value() + "/cancel"))
                    .append('\n');
        }
        if (booker.hasBundle()) {
            text.append("묶음권은 이 날만 포기하실 수 있습니다. 그날 몫을 환불하고 10%를 배상해 드리며, 나머지 날은 그대로 쓰실 수 있습니다.\n포기하기: ")
                    .append(webAddress.page("/tickets")).append('\n');
        }
        return text.toString();
    }
}
