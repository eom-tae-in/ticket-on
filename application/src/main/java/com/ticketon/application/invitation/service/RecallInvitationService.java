package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.RecallInvitationCommand;
import com.ticketon.application.invitation.port.in.RecallInvitationUseCase;
import com.ticketon.application.invitation.service.InvitationEditing.Locked;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationPeriod;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketErrorCode;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 초대권 회수 — 티켓을 "초대권 회수"로 취소하고 자리를 걸기 전 상태로 돌린다. 좌석 · 회차의 잠금은 티켓에 걸려 있어 함께 풀린다. */
@Service
public class RecallInvitationService implements RecallInvitationUseCase {

    private final InvitationEditing editing;
    private final InvitationStock stock;
    private final TicketRepository ticketRepository;
    private final Clock clock;

    RecallInvitationService(InvitationEditing editing, InvitationStock stock, TicketRepository ticketRepository, Clock clock) {
        this.editing = editing;
        this.stock = stock;
        this.ticketRepository = ticketRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void recall(RecallInvitationCommand command) {
        Locked locked = editing.lock(command.actingStaff(), command.eventId());
        Instant now = clock.instant();
        Invitation invitation = editing.invitation(command.eventId(), command.invitationId());
        List<Ticket> recalled = chosen(command, ticketRepository.findByParentForUpdate(TicketParentKind.INVITATION, command.invitationId()));
        recalled.forEach(ticket ->
                InvitationPeriod.requireRecallable(locked.target().event().status(), locked.target().schedule(), ticket, now));
        invitation.recall(recalled, now);

        recalled.forEach(ticketRepository::update);
        stock.withdraw(command.eventId(), recalled);
        editing.record(locked, "초대권 %d장 회수 · %s".formatted(recalled.size(), invitation.recipient()), now);
    }

    private static List<Ticket> chosen(RecallInvitationCommand command, List<Ticket> tickets) {
        if (command.ticketIds().isEmpty()) {
            return tickets.stream().filter(ticket -> !ticket.isCancelled()).toList();
        }
        List<Ticket> chosen = tickets.stream().filter(ticket -> command.ticketIds().contains(ticket.id().orElseThrow())).toList();
        if (chosen.size() < command.ticketIds().size()) {
            throw new NotFoundException(TicketErrorCode.TICKET_NOT_FOUND, "초대권 " + command.invitationId() + ", 티켓 " + command.ticketIds());
        }
        return chosen;
    }
}
