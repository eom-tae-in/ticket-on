package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.port.in.CancelEventCommand;
import com.ticketon.application.eventchange.port.in.CancelEventUseCase;
import com.ticketon.application.eventchange.port.in.CancellationResult;
import com.ticketon.application.eventchange.port.in.EventCancellationImpactResult;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Executed;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Request;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.eventchange.CancellableSessions;
import com.ticketon.domain.eventchange.CancellationInitiator;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 행사 취소 — 아직 시작하지 않은 회차를 모두 취소한다. 실행은 {@link SessionCancellationExecutor}가 하고, 관리자의 정지 3단계도 그것을
 * {@link CancellationInitiator#ADMIN}으로 부른다.
 */
@Service
public class CancelEventService implements CancelEventUseCase {

    private final EventChangeEditing editing;
    private final SessionCancellationExecutor executor;
    private final CancellationEstimator estimator;
    private final CancellationFollowUp followUp;

    CancelEventService(EventChangeEditing editing, SessionCancellationExecutor executor, CancellationEstimator estimator,
            CancellationFollowUp followUp) {
        this.editing = editing;
        this.executor = executor;
        this.estimator = estimator;
        this.followUp = followUp;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventCancellationImpactResult preview(ActingStaff actingStaff, long eventId) {
        Target target = editing.read(actingStaff, eventId, StaffAction.CANCEL_EVENT);
        CancellableSessions cancellable = new CancellableSessions(target.schedule(), target.now());
        Set<Long> cancelling = cancellable.allUnstarted();
        long open = target.schedule().sessions().stream().filter(session -> !session.isCancelled()).count();
        return new EventCancellationImpactResult(target.title(), cancelling.size(), (int) open - cancelling.size(),
                estimator.estimate(target.schedule(), cancelling, TicketCancellationReason.EVENT_CANCELLED, target.now()),
                cancellable.outcomeOf(cancelling));
    }

    @Override
    @Transactional
    public CancellationResult cancel(CancelEventCommand command) {
        Target target = editing.lock(command.actingStaff(), command.eventId(), StaffAction.CANCEL_EVENT);
        Set<Long> cancelling = new CancellableSessions(target.schedule(), target.now()).allUnstarted();
        target.requireTitle(command.eventTitle());
        Executed executed = executor.execute(target.event(), target.schedule(), new Request(cancelling, TicketCancellationReason.EVENT_CANCELLED,
                command.cancellation().cause(), command.cancellation().explanation(), CancellationInitiator.ORGANIZER, Optional.empty()),
                target.now());
        editing.record(target, "행사 취소: 남은 %d회차 (%s)".formatted(cancelling.size(), command.cancellation().cause().label()));
        followUp.start(executed);
        return CancelSessionService.resultOf(executed);
    }
}
