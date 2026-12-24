package com.ticketon.application.eventchange.service;

import com.ticketon.application.event.port.out.EventTicketHistoryPort;
import com.ticketon.application.eventchange.port.in.EventChangeRequestsUseCase;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.PendingEventChangeResult;
import com.ticketon.application.eventchange.port.in.PostponementFormResult;
import com.ticketon.application.eventchange.port.in.RequestPostponementCommand;
import com.ticketon.application.eventchange.port.in.RequestPostponementUseCase;
import com.ticketon.application.eventchange.port.in.RequestVenueChangeCommand;
import com.ticketon.application.eventchange.port.in.RequestVenueChangeUseCase;
import com.ticketon.application.eventchange.port.in.VenueChangeFormResult;
import com.ticketon.application.eventchange.port.in.VenueChangeFormResult.MovingSession;
import com.ticketon.application.eventchange.port.out.EventChangeRequestRepository;
import com.ticketon.application.eventchange.port.out.FloorPlanDraftRepository;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventEditScope;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.eventchange.CancellableSessions;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.eventchange.EventChangeRequest;
import com.ticketon.domain.eventchange.EventChangeRequestKind;
import com.ticketon.domain.eventchange.NewFloorPlan;
import com.ticketon.domain.eventchange.SessionMove;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import com.ticketon.domain.eventchange.SessionMoves;
import com.ticketon.domain.eventchange.VenueMove;
import com.ticketon.domain.organizer.StaffAction;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 연기 · 장소 변경 신청 — 신청은 일정을 바꾸지 않는다. 바꾸는 일은 관리자가 승인할 때 {@link DecideEventChangeService}가 한다. */
@Service
public class EventChangeRequestService implements RequestPostponementUseCase, RequestVenueChangeUseCase, EventChangeRequestsUseCase {

    private final EventChangeEditing editing;
    private final AffectedTickets affectedTickets;
    private final EventTicketHistoryPort eventTicketHistoryPort;
    private final EventChangeRequestRepository requestRepository;
    private final FloorPlanDraftRepository draftRepository;
    private final FloorPlanReplacement floorPlanReplacement;

    EventChangeRequestService(EventChangeEditing editing, AffectedTickets affectedTickets,
            EventTicketHistoryPort eventTicketHistoryPort, EventChangeRequestRepository requestRepository,
            FloorPlanDraftRepository draftRepository, FloorPlanReplacement floorPlanReplacement) {
        this.editing = editing;
        this.affectedTickets = affectedTickets;
        this.eventTicketHistoryPort = eventTicketHistoryPort;
        this.requestRepository = requestRepository;
        this.draftRepository = draftRepository;
        this.floorPlanReplacement = floorPlanReplacement;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PostponementFormResult form(EventSessionQuery query) {
        Target target = editing.read(query.actingStaff(), query.eventId(), StaffAction.REQUEST_POSTPONEMENT);
        Set<Long> sessionIds = new CancellableSessions(target.schedule(), target.now()).one(query.sessionId());
        return new PostponementFormResult(DateAndTime.of(target.schedule(), query.sessionId()), affectedTickets.read(sessionIds).ticketCount(),
                affectedTickets.countInvitationTickets(sessionIds), requestRepository.findPending(query.eventId()).stream()
                        .anyMatch(request -> request.sessionMoves().sessionIds().contains(query.sessionId())));
    }

    @Override
    @Transactional
    public long request(RequestPostponementCommand command) {
        Target target = editing.lock(command.actingStaff(), command.eventId(), StaffAction.REQUEST_POSTPONEMENT);
        SessionMove move = SessionMove.plan(target.schedule(), command.sessionId(), command.newTime(), target.now());
        return submit(target, null, new SessionMoves(List.of(move)), null, command.reason());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public VenueChangeFormResult form(ActingStaff actingStaff, long eventId) {
        Target target = editing.read(actingStaff, eventId, StaffAction.REQUEST_VENUE_CHANGE);
        Set<Long> unstarted = target.schedule().unstartedSessions(target.now()).stream().map(session -> session.id().orElseThrow())
                .collect(Collectors.toSet());
        List<EventSession> remaining = EventChangeRequest.remainingSessions(target.schedule(), target.now());
        Set<Long> remainingIds = remaining.stream().map(session -> session.id().orElseThrow()).collect(Collectors.toSet());
        return new VenueChangeFormResult(target.event().basicInformation().venue(), needsApproval(target),
                remaining.stream().sorted(Comparator.comparing(session -> target.schedule().timesOf(session).startsAt()))
                        .map(session -> session.id().orElseThrow())
                        .map(id -> new MovingSession(id, DateAndTime.of(target.schedule(), id), unstarted.contains(id))).toList(),
                affectedTickets.read(remainingIds).ticketCount(), affectedTickets.countInvitationTickets(remainingIds),
                requestRepository.findPending(eventId).stream().anyMatch(request -> request.kind() == EventChangeRequestKind.VENUE_CHANGE));
    }

    @Override
    @Transactional
    public long request(RequestVenueChangeCommand command) {
        Target target = editing.lock(command.actingStaff(), command.eventId(), StaffAction.REQUEST_VENUE_CHANGE);
        if (!needsApproval(target)) {
            throw new RuleViolationException(EventChangeErrorCode.VENUE_CHANGE_NEEDS_NO_APPROVAL, "행사 " + command.eventId());
        }
        VenueMove venueMove = new VenueMove(target.event().basicInformation().venue(), command.venue(), command.venueDetails(), command.mapLink());
        SessionMoves moves = new SessionMoves(command.newTimes().entrySet().stream()
                .map(entry -> SessionMove.plan(target.schedule(), entry.getKey(), entry.getValue(), target.now())).toList());
        return submit(target, venueMove, moves, command.newFloorPlan() ? newFloorPlanOf(target, command.seatOfTicket()) : null, command.reason());
    }

    /** 고치던 초안과 재배정 안 전체 — 주최자가 조정하지 않은 자리도 신청할 때의 안으로 남긴다. */
    private NewFloorPlan newFloorPlanOf(Target target, Map<Long, Long> chosen) {
        long draftEventId = draftRepository.findOpenDraft(target.eventId()).orElseThrow(
                () -> new RuleViolationException(EventChangeErrorCode.NEW_FLOOR_PLAN_REQUIRED, "행사 " + target.eventId()));
        return new NewFloorPlan(draftEventId, floorPlanReplacement.propose(target.schedule(), draftEventId, chosen).plan()
                .requireEnoughSeats().requireKept(chosen).seatOfTicket());
    }

    /** 예매가 열리기 전이고 초대권도 없으면 승인 없이 바로 고친다. */
    private boolean needsApproval(Target target) {
        return target.event().editScope() != EventEditScope.EVERYTHING_EXCEPT_INVITED
                || eventTicketHistoryPort.hasLiveInvitation(target.eventId());
    }

    private long submit(Target target, VenueMove venueMove, SessionMoves moves, NewFloorPlan newFloorPlan, ChangeReason reason) {
        String summary = EventChangeText.changeOf(venueMove, moves);
        EventChangeRequest request = requestRepository.add(EventChangeRequest.submit(target.event(), target.schedule(), venueMove, moves,
                newFloorPlan, reason, target.staff().orElseThrow().staffAccountId(), requestRepository.findPending(target.eventId()), target.now()));
        editing.record(target, summary + " 신청");
        return request.id().orElseThrow();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingEventChangeResult> pending(ActingStaff actingStaff, long eventId) {
        editing.read(actingStaff, eventId, StaffAction.REQUEST_POSTPONEMENT);
        return requestRepository.findPending(eventId).stream().map(PendingEventChangeResult::from).toList();
    }

    @Override
    @Transactional
    public void withdraw(ActingStaff actingStaff, long eventId, long requestId) {
        Target target = editing.lock(actingStaff, eventId, StaffAction.REQUEST_POSTPONEMENT);
        EventChangeRequest request = requestRepository.findByIdForUpdate(requestId).filter(found -> found.eventId() == eventId)
                .orElseThrow(() -> new NotFoundException(EventChangeErrorCode.CHANGE_REQUEST_NOT_FOUND, "신청 " + requestId));
        request.withdraw(target.now());
        requestRepository.updateStatus(request);
        editing.record(target, EventChangeText.changeOf(request.venueMove().orElse(null), request.sessionMoves()) + " 신청 취소");
    }
}
