package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.EntryJudgementResult;
import com.ticketon.application.checkin.port.in.ScanTicketCommand;
import com.ticketon.application.checkin.port.in.ScanTicketUseCase;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScanTicketService implements ScanTicketUseCase {

    private final CheckinDesks desks;
    private final TicketGate ticketGate;
    private final Clock clock;

    ScanTicketService(CheckinDesks desks, TicketGate ticketGate, Clock clock) {
        this.desks = desks;
        this.ticketGate = ticketGate;
        this.clock = clock;
    }

    @Override
    @Transactional
    public EntryJudgementResult scan(ScanTicketCommand command) {
        return ticketGate.enterByQr(desks.open(command.device()), command.qrText(), command.force(), clock.instant());
    }
}
