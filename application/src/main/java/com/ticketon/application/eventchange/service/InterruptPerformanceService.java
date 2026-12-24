package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.port.in.CancellationResult;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.InterruptPerformanceCommand;
import com.ticketon.application.eventchange.port.in.InterruptPerformanceUseCase;
import com.ticketon.application.eventchange.port.in.InterruptionImpactResult;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Executed;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Request;
import com.ticketon.domain.eventchange.CancellationInitiator;
import com.ticketon.domain.eventchange.InterruptibleSession;
import com.ticketon.domain.eventchange.PerformanceInterruption;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 공연 중단 처리 — 판정은 {@link PerformanceInterruption}이, 실행은 {@link SessionCancellationExecutor}가 한다. */
@Service
public class InterruptPerformanceService implements InterruptPerformanceUseCase {

    private final EventChangeEditing editing;
    private final SessionCancellationExecutor executor;
    private final CancellationEstimator estimator;
    private final CancellationFollowUp followUp;

    InterruptPerformanceService(EventChangeEditing editing, SessionCancellationExecutor executor, CancellationEstimator estimator,
            CancellationFollowUp followUp) {
        this.editing = editing;
        this.executor = executor;
        this.estimator = estimator;
        this.followUp = followUp;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public InterruptionImpactResult preview(EventSessionQuery query) {
        Target target = editing.read(query.actingStaff(), query.eventId(), StaffAction.HANDLE_PERFORMANCE_INTERRUPTION);
        target.requireNotSettled();
        InterruptibleSession session = InterruptibleSession.of(target.schedule(), query.sessionId(), target.now());
        return new InterruptionImpactResult(EventChangeText.dayOf(target.schedule(), query.sessionId()),
                EventChangeText.startOf(target.schedule(), query.sessionId()), session.startedAt(), session.plannedEnd(),
                session.refundableUntil(), estimator.estimate(target.schedule(), Set.of(query.sessionId()),
                        TicketCancellationReason.PERFORMANCE_STOPPED, target.now()));
    }

    @Override
    @Transactional
    public CancellationResult interrupt(InterruptPerformanceCommand command) {
        Target target = editing.lock(command.actingStaff(), command.eventId(), StaffAction.HANDLE_PERFORMANCE_INTERRUPTION);
        target.requireNotSettled();
        PerformanceInterruption interruption = InterruptibleSession.of(target.schedule(), command.sessionId(), target.now())
                .stopAt(command.stoppedAt());
        Executed executed = executor.execute(target.event(), target.schedule(), new Request(Set.of(command.sessionId()),
                TicketCancellationReason.PERFORMANCE_STOPPED, command.cancellation().cause(), command.cancellation().explanation(),
                CancellationInitiator.ORGANIZER, Optional.of(interruption.stoppedAt())), target.now());
        editing.record(target, "공연 중단 처리: %s (%s)".formatted(EventChangeText.shortDateOf(target.schedule(), command.sessionId()),
                command.cancellation().cause().label()));
        followUp.start(executed);
        return CancelSessionService.resultOf(executed);
    }
}
