package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.DayBeforeReminderRepository;
import com.ticketon.application.booking.query.DayBeforeReminder;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 리마인더 하나를 기록하고 보낸다. 기록이 먼저라 두 작업이 같이 돌아도 한 번만 간다. */
@Component
class DayBeforeReminderSender {

    private final DayBeforeReminderRepository reminderRepository;
    private final TicketRepository ticketRepository;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final WebAddress webAddress;

    DayBeforeReminderSender(DayBeforeReminderRepository reminderRepository, TicketRepository ticketRepository,
            SendNotificationUseCase sendNotificationUseCase, WebAddress webAddress) {
        this.reminderRepository = reminderRepository;
        this.ticketRepository = ticketRepository;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.webAddress = webAddress;
    }

    @Transactional
    public boolean send(EventForSale sale, DayBeforeReminder reminder, LocalDate sessionDate, Instant now) {
        long sessionId = reminder.sessionId();
        List<Ticket> tickets = ticketRepository.findByParents(TicketParentKind.BOOKING, reminder.bookingIds()).stream()
                .filter(ticket -> !ticket.isCancelled() && ticket.sessionIds().contains(sessionId) && !ticket.isForfeited(sessionId))
                .toList();
        if (tickets.isEmpty() || !reminderRepository.recordSent(reminder, sessionDate, now)) {
            return false;
        }
        sendNotificationUseCase.send(DayBeforeReminderNotice.of(sale, reminder, tickets, webAddress));
        return true;
    }
}
