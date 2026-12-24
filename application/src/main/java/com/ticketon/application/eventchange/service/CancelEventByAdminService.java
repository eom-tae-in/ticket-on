package com.ticketon.application.eventchange.service;

import com.ticketon.application.eventchange.port.in.CancelEventByAdminUseCase;
import com.ticketon.application.eventchange.port.in.CancellationResult;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Executed;
import com.ticketon.application.eventchange.service.SessionCancellationExecutor.Request;
import com.ticketon.domain.eventchange.CancellableSessions;
import com.ticketon.domain.eventchange.CancellationCause;
import com.ticketon.domain.eventchange.CancellationInitiator;
import com.ticketon.domain.ticket.TicketCancellationReason;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 행사 강제 취소 — {@link CancelEventService}와 같은 실행기를 쓰고 주체만 관리자다. */
@Service
public class CancelEventByAdminService implements CancelEventByAdminUseCase {

    private final EventChangeEditing editing;
    private final SessionCancellationExecutor executor;
    private final CancellationFollowUp followUp;
    private final AffectedTickets affectedTickets;

    CancelEventByAdminService(EventChangeEditing editing, SessionCancellationExecutor executor, CancellationFollowUp followUp,
            AffectedTickets affectedTickets) {
        this.editing = editing;
        this.executor = executor;
        this.followUp = followUp;
        this.affectedTickets = affectedTickets;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<CancellationResult> cancel(long eventId, boolean includingPast) {
        Target target = editing.lockForAdmin(eventId);
        target.requireNotSettled();
        Set<Long> cancelling = new CancellableSessions(target.schedule(), target.now()).forcedByAdmin(includingPast);
        if (cancelling.isEmpty()) {
            return Optional.empty();
        }
        Executed executed = executor.execute(target.event(), target.schedule(), new Request(cancelling, TicketCancellationReason.EVENT_CANCELLED,
                CancellationCause.ORGANIZER_CIRCUMSTANCES, Optional.empty(), CancellationInitiator.ADMIN, Optional.empty()), target.now());
        followUp.start(executed);
        return Optional.of(CancelSessionService.resultOf(executed));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public int countBookers(long eventId, boolean includingPast) {
        Target target = editing.readForAdmin(eventId);
        Set<Long> cancelling = new CancellableSessions(target.schedule(), target.now()).forcedByAdmin(includingPast);
        return cancelling.isEmpty() ? 0 : affectedTickets.read(cancelling).bookers().size();
    }
}
