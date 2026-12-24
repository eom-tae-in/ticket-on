package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.port.in.CancelSessionCommand;
import com.ticketon.application.eventchange.port.in.CancelSessionUseCase;
import com.ticketon.application.eventchange.port.in.CancellationImpact;
import com.ticketon.application.eventchange.port.in.CancellationResult;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.SessionCancellationImpactResult;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Executed;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Request;
import com.ticketon.application.inventory.port.out.RemainingSeatsQueryPort;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.eventchange.CancellableSessions;
import com.ticketon.domain.eventchange.CancellationInitiator;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 회차 취소 — 실행은 {@link SessionCancellationExecutor}가 한다. */
@Service
public class CancelSessionService implements CancelSessionUseCase {

    private final EventChangeEditing editing;
    private final SessionCancellationExecutor executor;
    private final CancellationEstimator estimator;
    private final CancellationFollowUp followUp;
    private final RemainingSeatsQueryPort remainingSeatsQueryPort;

    CancelSessionService(EventChangeEditing editing, SessionCancellationExecutor executor, CancellationEstimator estimator,
            CancellationFollowUp followUp, RemainingSeatsQueryPort remainingSeatsQueryPort) {
        this.editing = editing;
        this.executor = executor;
        this.estimator = estimator;
        this.followUp = followUp;
        this.remainingSeatsQueryPort = remainingSeatsQueryPort;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SessionCancellationImpactResult preview(EventSessionQuery query) {
        Target target = editing.read(query.actingStaff(), query.eventId(), StaffAction.CANCEL_SESSION);
        long sessionId = query.sessionId();
        CancellableSessions cancellable = new CancellableSessions(target.schedule(), target.now());
        Set<Long> cancelling = cancellable.one(sessionId);
        CancellationImpact impact = estimator.estimate(target.schedule(), cancelling, TicketCancellationReason.SESSION_CANCELLED, target.now());
        int remaining = remainingElsewhere(target, sessionId);
        return new SessionCancellationImpactResult(target.title(), EventChangeText.dayOf(target.schedule(), sessionId),
                EventChangeText.startOf(target.schedule(), sessionId), impact, remaining, impact.tickets() <= remaining,
                cancellable.outcomeOf(cancelling));
    }

    /** 지금 살 수 있는 다른 회차에 남은 자리 — 판매를 잠시 멈췄어도 회차가 열려 있으면 센다. */
    private int remainingElsewhere(Target target, long sessionId) {
        List<Long> open = target.schedule().sessions().stream()
                .filter(session -> !session.isCancelled() && session.id().orElseThrow() != sessionId)
                .filter(session -> target.schedule().timesOf(session).status(target.event().bookingSettings(), target.now()) == SessionStatus.ON_SALE)
                .map(session -> session.id().orElseThrow()).toList();
        return remainingSeatsQueryPort.remainingIn(open).stream().mapToInt(zone -> zone.seats().remaining()).sum();
    }

    @Override
    @Transactional
    public CancellationResult cancel(CancelSessionCommand command) {
        Target target = editing.lock(command.actingStaff(), command.eventId(), StaffAction.CANCEL_SESSION);
        Set<Long> cancelling = new CancellableSessions(target.schedule(), target.now()).one(command.sessionId());
        target.requireTitle(command.eventTitle());
        String date = EventChangeText.shortDateOf(target.schedule(), command.sessionId());
        Executed executed = executor.execute(target.event(), target.schedule(), new Request(cancelling,
                TicketCancellationReason.SESSION_CANCELLED, command.cancellation().cause(), command.cancellation().explanation(),
                CancellationInitiator.ORGANIZER, Optional.empty()), target.now());
        editing.record(target, "회차 취소: %s (%s)".formatted(date, command.cancellation().cause().label()));
        followUp.start(executed);
        return resultOf(executed);
    }

    static CancellationResult resultOf(Executed executed) {
        return new CancellationResult(executed.event().status(), executed.ticketCount(), executed.refundTotal().won(),
                executed.compensationTotal().won(), executed.cancellation().cause().holdsCompensation());
    }
}
