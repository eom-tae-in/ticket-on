package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.ResendInvitationCommand;
import com.ticketon.application.invitation.port.out.InvitationRepository;
import com.ticketon.application.invitation.service.InvitationEditing.Locked;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationErrorCode;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 다시 보낼 수단과 연락처를 초대권에 적고 보낼 글을 만든다. 보내는 일은 커밋된 뒤 {@link ResendInvitationService}가 한다. */
@Component
class InvitationDeliveryChanger {

    private final InvitationEditing editing;
    private final InvitationRepository invitationRepository;
    private final TicketRepository ticketRepository;
    private final WebAddress webAddress;
    private final Clock clock;

    InvitationDeliveryChanger(InvitationEditing editing, InvitationRepository invitationRepository, TicketRepository ticketRepository,
            WebAddress webAddress, Clock clock) {
        this.editing = editing;
        this.invitationRepository = invitationRepository;
        this.ticketRepository = ticketRepository;
        this.webAddress = webAddress;
        this.clock = clock;
    }

    @Transactional
    public SendNotificationCommand change(ResendInvitationCommand command) {
        Locked locked = editing.lock(command.actingStaff(), command.eventId());
        Invitation invitation = editing.invitation(command.eventId(), command.invitationId());
        List<Ticket> liveTickets = ticketRepository.findByParent(TicketParentKind.INVITATION, command.invitationId()).stream()
                .filter(ticket -> !ticket.isCancelled())
                .toList();
        if (liveTickets.isEmpty()) {
            throw new RuleViolationException(InvitationErrorCode.INVITATION_ALREADY_RECALLED, "초대권 " + command.invitationId());
        }
        invitation.deliverBy(command.delivery(), command.contact());

        invitationRepository.update(invitation);
        editing.record(locked, "초대권 다시 보냄 · " + invitation.recipient(), clock.instant());
        return InvitationNotice.of(locked.target(), invitation, liveTickets, webAddress).orElseThrow();
    }
}
