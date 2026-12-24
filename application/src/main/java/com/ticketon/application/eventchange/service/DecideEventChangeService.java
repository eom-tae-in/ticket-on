package com.ticketon.application.eventchange.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.service.EventChangeHistoryRecorder;
import com.ticketon.application.event.service.EventScheduleSaver;
import com.ticketon.application.event.service.EventScheduleSaver.SessionPlacement;
import com.ticketon.application.eventchange.port.in.DecideEventChangeUseCase;
import com.ticketon.application.eventchange.port.in.DecidedEventChangeResult;
import com.ticketon.application.eventchange.port.in.EventChangeReviewResult;
import com.ticketon.application.eventchange.port.out.EventChangeRequestRepository;
import com.ticketon.application.eventchange.service.AffectedTickets.Affected;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.EventChangeHistory;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.eventchange.EventChangeRequest;
import com.ticketon.domain.organizer.RejectionReason;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 연기 · 장소 변경의 승인과 반려. <b>잠금 순서</b> — 행사 줄 → 신청 줄 → 회차 줄 → 예매 건 줄(id 순) → 티켓 줄. 행사 줄을 잠가 주최자의 신청 취소 · 회차 취소와
 * 겹치지 않는다. 승인한 때에 이미 산 표에만 공제 면제가 붙는다 — 뒤에 산 사람은 바뀐 내용을 알고 산 것이다.
 */
@Service
public class DecideEventChangeService implements DecideEventChangeUseCase {

    private final EventChangeRequestRepository requestRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final OrganizerRepository organizerRepository;
    private final EventScheduleSaver scheduleSaver;
    private final EventChangeHistoryRecorder historyRecorder;
    private final AffectedTickets affectedTickets;
    private final FloorPlanReplacement floorPlanReplacement;
    private final ChangeNoticeSender noticeSender;
    private final ScheduleChangeNotices notices;
    private final AfterCommitExecution afterCommitExecution;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    DecideEventChangeService(EventChangeRequestRepository requestRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, OrganizerRepository organizerRepository, EventScheduleSaver scheduleSaver,
            EventChangeHistoryRecorder historyRecorder, AffectedTickets affectedTickets, FloorPlanReplacement floorPlanReplacement,
            ChangeNoticeSender noticeSender, ScheduleChangeNotices notices,
            AfterCommitExecution afterCommitExecution, SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.requestRepository = requestRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.organizerRepository = organizerRepository;
        this.scheduleSaver = scheduleSaver;
        this.historyRecorder = historyRecorder;
        this.affectedTickets = affectedTickets;
        this.floorPlanReplacement = floorPlanReplacement;
        this.noticeSender = noticeSender;
        this.notices = notices;
        this.afterCommitExecution = afterCommitExecution;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    private record Locked(Event event, EventSchedule schedule, EventChangeRequest request, Instant now) {

        DecidedEventChangeResult result() {
            return new DecidedEventChangeResult(request.kind(), event.basicInformation().title().value() + " · "
                    + EventChangeText.changeOf(request.venueMove().orElse(null), request.sessionMoves()), now);
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public EventChangeReviewResult review(long requestId) {
        EventChangeRequest request = requestRepository.findById(requestId).orElseThrow(() -> notFound(requestId));
        Event event = eventRepository.findById(request.eventId()).orElseThrow();
        EventSchedule schedule = scheduleRepository.findByEventId(request.eventId()).orElseThrow();
        Set<Long> sessionIds = request.venueMove().isEmpty() ? request.sessionMoves().sessionIds()
                : EventChangeRequest.remainingSessions(schedule, clock.instant()).stream().map(session -> session.id().orElseThrow())
                        .collect(Collectors.toSet());
        return new EventChangeReviewResult(requestId, request.kind(),
                organizerRepository.findById(event.organizerId()).orElseThrow().name().value(), event.basicInformation().title().value(),
                request.venueMove().orElse(null), request.sessionMoves().values(), request.reason().value(), request.requestedAt(),
                affectedTickets.read(sessionIds).ticketCount(), affectedTickets.countInvitationTickets(sessionIds),
                request.newFloorPlan().isPresent(), floorPlanReplacement.reassignmentOf(request, schedule), request.status(),
                request.closedAt().orElse(null), request.rejectionReason().map(RejectionReason::text).orElse(null));
    }

    private Locked lock(long requestId) {
        long eventId = requestRepository.findById(requestId).orElseThrow(() -> notFound(requestId)).eventId();
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow(() -> notFound(requestId));
        return new Locked(event, scheduleRepository.findByEventId(eventId).orElseThrow(),
                requestRepository.findByIdForUpdate(requestId).orElseThrow(() -> notFound(requestId)), clock.instant());
    }

    private static NotFoundException notFound(long requestId) {
        return new NotFoundException(EventChangeErrorCode.CHANGE_REQUEST_NOT_FOUND, "신청 " + requestId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public DecidedEventChangeResult approve(long requestId) {
        Locked locked = lock(requestId);
        Event event = locked.event();
        EventSchedule schedule = locked.schedule();
        EventChangeRequest request = locked.request();
        Instant now = locked.now();
        event.advanceByTime(schedule, now);
        Set<Long> sessionIds = request.affectedSessionIds(schedule, now);
        scheduleRepository.lockForChange(sessionIds);
        Map<Long, SessionPlacement> placementsBefore = EventScheduleSaver.placementsOf(schedule);
        EventBasicInformation informationBefore = event.basicInformation();

        request.approve(event, schedule, now);
        EventScheduleSaver.Saved saved = scheduleSaver.save(event, schedule, placementsBefore, now);
        requestRepository.updateStatus(request);
        historyRecorder.recordBy(request.requesterStaffAccountId(), event, EventChangeHistory.basicInformationVersions(event, informationBefore),
                now);
        Affected affected = affectedTickets.exemptForChange(event.id().orElseThrow(), sessionIds, request.kind().exemptionCause(), now);
        Map<Long, String> movedSeats = request.newFloorPlan().map(plan -> floorPlanReplacement.apply(request, plan, schedule, now)).orElse(Map.of());

        noticeSender.start(affected, notices.approved(event, saved.schedule(), saved.movedBefore(), request, movedSeats));
        afterCommitExecution.run("변경 승인 알림 · 신청 " + requestId, () -> AfterCommitExecution.forEach("변경 승인 알림",
                List.of(notices.approvedToOrganizer(event, request, affected)), sendNotificationUseCase::send));
        return locked.result();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public DecidedEventChangeResult reject(long requestId, RejectionReason reason) {
        Locked locked = lock(requestId);
        locked.request().reject(reason, locked.now());
        requestRepository.updateStatus(locked.request());
        sendNotificationUseCase.send(notices.rejectedToOrganizer(locked.event(), locked.request(), reason));
        return locked.result();
    }
}
