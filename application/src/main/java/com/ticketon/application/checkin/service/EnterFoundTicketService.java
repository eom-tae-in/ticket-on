package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.EnterFoundTicketCommand;
import com.ticketon.application.checkin.port.in.EnterFoundTicketUseCase;
import com.ticketon.application.checkin.port.in.EntryJudgementResult;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EnterFoundTicketService implements EnterFoundTicketUseCase {

    private final CheckinDesks desks;
    private final TicketGate ticketGate;
    private final Clock clock;

    EnterFoundTicketService(CheckinDesks desks, TicketGate ticketGate, Clock clock) {
        this.desks = desks;
        this.ticketGate = ticketGate;
        this.clock = clock;
    }

    @Override
    @Transactional
    public EntryJudgementResult enter(EnterFoundTicketCommand command) {
        return ticketGate.enterByTicketId(desks.open(command.device()), command.ticketId(), command.force(), clock.instant());
    }
}
