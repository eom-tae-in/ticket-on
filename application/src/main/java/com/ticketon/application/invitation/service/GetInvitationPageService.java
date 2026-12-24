package com.ticketon.application.invitation.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.invitation.port.in.GetInvitationPageUseCase;
import com.ticketon.application.invitation.port.in.InvitationPageResult;
import com.ticketon.application.invitation.port.in.InvitationPageResult.TicketLine;
import com.ticketon.application.invitation.port.out.InvitationRepository;
import com.ticketon.application.invitation.service.InvitationTickets.Shown;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationErrorCode;
import com.ticketon.domain.invitation.InvitationLinkKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketDisplay;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 초대권 링크 페이지 — 그 초대권의 티켓만 보인다. 회수 · 취소된 줄에는 QR 열쇠를 싣지 않는다. */
@Service
public class GetInvitationPageService implements GetInvitationPageUseCase {

    private final InvitationRepository invitationRepository;
    private final InvitationTickets invitationTickets;
    private final EventRepository eventRepository;
    private final Clock clock;

    GetInvitationPageService(InvitationRepository invitationRepository, InvitationTickets invitationTickets, EventRepository eventRepository,
            Clock clock) {
        this.invitationRepository = invitationRepository;
        this.invitationTickets = invitationTickets;
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public InvitationPageResult get(String linkKey) {
        Invitation invitation = Optional.of(linkKey).filter(InvitationLinkKey::isValid)
                .flatMap(key -> invitationRepository.findByLinkKey(new InvitationLinkKey(key)))
                .orElseThrow(() -> new NotFoundException(InvitationErrorCode.INVITATION_NOT_FOUND));
        long invitationId = invitation.id().orElseThrow();
        Event event = eventRepository.findById(invitation.eventId())
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + invitation.eventId()));
        Shown shown = invitationTickets.read(invitation.eventId(), List.of(invitationId));
        Instant now = clock.instant();
        return invitation.linkInvalidReason(shown.of(invitationId), event.status(), shown.sessionTimes(), now)
                .<InvitationPageResult>map(InvitationPageResult.Invalid::new)
                .orElseGet(() -> new InvitationPageResult.Opened(invitation.kind(), invitation.recipient().value(),
                        event.basicInformation().title().value(), event.basicInformation().venue().name(), shown.sessionsOf(invitationId),
                        shown.of(invitationId).stream().map(ticket -> lineOf(shown, ticket, now)).toList()));
    }

    private static TicketLine lineOf(Shown shown, Ticket ticket, Instant now) {
        TicketDisplay display = shown.displayOf(ticket, now);
        return new TicketLine(shown.placeOf(ticket), shown.zoneNameOf(ticket), ticket.number().shortValue(), display.status(),
                display.label(), shown.enteredSessionIdsOf(ticket), display.showsQrAndShareButtons() ? Optional.of(ticket.qrKey().value()) : Optional.empty());
    }
}
