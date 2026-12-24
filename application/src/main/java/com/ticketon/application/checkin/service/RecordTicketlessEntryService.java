package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.RecordTicketlessEntryCommand;
import com.ticketon.application.checkin.port.in.RecordTicketlessEntryUseCase;
import com.ticketon.application.checkin.port.out.TicketlessEntryRepository;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.checkin.CheckinErrorCode;
import com.ticketon.domain.checkin.TicketlessEntry;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventSession;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecordTicketlessEntryService implements RecordTicketlessEntryUseCase {

    private final CheckinDesks desks;
    private final TicketlessEntryRepository ticketlessEntryRepository;
    private final Clock clock;

    RecordTicketlessEntryService(CheckinDesks desks, TicketlessEntryRepository ticketlessEntryRepository, Clock clock) {
        this.desks = desks;
        this.ticketlessEntryRepository = ticketlessEntryRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(RecordTicketlessEntryCommand command) {
        if (!command.device().isStaff()) {
            throw new PermissionDeniedException(CheckinErrorCode.TICKETLESS_ENTRY_STAFF_ONLY, command.device().account().principalName());
        }
        CheckinDesk desk = desks.open(command.device());
        Instant now = clock.instant();
        EventSession session = desk.hours().currentSession(now)
                .filter(current -> desk.schedule().timesOf(current).date().equals(KoreanTime.toDate(now)))
                .orElseThrow(() -> new RuleViolationException(CheckinErrorCode.TICKETLESS_ENTRY_NO_SESSION_TODAY, "행사 " + desk.eventId()));
        ticketlessEntryRepository.add(new TicketlessEntry(desk.eventId(), session.id().orElseThrow(), desk.requireEntrance().id().orElseThrow(), now,
                command.headCount(), command.reason(), command.reasonDetail(), desk.staffAccountId()));
    }
}
