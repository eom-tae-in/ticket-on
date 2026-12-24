package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.IssueInvitationsCommand;
import com.ticketon.application.invitation.port.in.IssueInvitationsCommand.Guest;
import com.ticketon.application.invitation.port.in.IssuedInvitationResult;
import com.ticketon.application.invitation.port.out.InvitationRepository;
import com.ticketon.application.invitation.service.InvitationEditing.Locked;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationKind;
import com.ticketon.domain.invitation.InvitationLinkKey;
import com.ticketon.domain.invitation.InvitationNumber;
import com.ticketon.domain.invitation.InvitationPeriod;
import com.ticketon.domain.invitation.InvitedPlace;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 초대권과 티켓을 저장하고 재고에 건다. 재고가 하나라도 거절하면 모두 되돌린다. 링크를 보내는 일은 커밋된 뒤 {@link IssueInvitationsService}가 한다.
 * <p>
 * 티켓은 초대권마다 저장하지만 재고에는 <b>한꺼번에</b> 건다 — 잠글 줄을 한 번에 정해진 순서로 잠근다.
 */
@Component
class InvitationIssuer {

    private final InvitationEditing editing;
    private final InvitationStock stock;
    private final InvitationRepository invitationRepository;
    private final TicketRepository ticketRepository;
    private final TokenGenerator tokenGenerator;
    private final WebAddress webAddress;
    private final Clock clock;

    InvitationIssuer(InvitationEditing editing, InvitationStock stock, InvitationRepository invitationRepository,
            TicketRepository ticketRepository, TokenGenerator tokenGenerator, WebAddress webAddress, Clock clock) {
        this.editing = editing;
        this.stock = stock;
        this.invitationRepository = invitationRepository;
        this.ticketRepository = ticketRepository;
        this.tokenGenerator = tokenGenerator;
        this.webAddress = webAddress;
        this.clock = clock;
    }

    @Transactional
    public Issued issue(IssueInvitationsCommand command) {
        Locked locked = editing.lock(command.actingStaff(), command.eventId());
        Instant now = clock.instant();
        InvitationEvent target = locked.target();
        InvitationPeriod.requireIssuable(target.event().status(), command.confirmed());
        List<Long> sessionIds = InvitationPeriod.requireOpenSessions(target.schedule(), command.sessionIds(), now);

        List<Invitation> invitations = invitationRepository.addAll(command.guests().stream()
                .map(guest -> newInvitation(command, guest, now))
                .toList());
        List<List<Ticket>> ticketsByInvitation = new ArrayList<>();
        for (int index = 0; index < invitations.size(); index++) {
            List<Ticket> tickets = invitations.get(index).issueTickets(placesOf(command, command.guests().get(index), target), sessionIds,
                    () -> QrKey.issue(tokenGenerator.urlSafe(QrKey.LENGTH)));
            ticketsByInvitation.add(ticketRepository.addAll(command.eventId(), tickets));
        }
        stock.issue(command.eventId(), ticketsByInvitation.stream().flatMap(List::stream).toList(), target.statusesOf(sessionIds, now));

        editing.record(locked, summaryOf(command), now);
        List<IssuedInvitationResult> results = new ArrayList<>();
        List<SendNotificationCommand> notices = new ArrayList<>();
        for (int index = 0; index < invitations.size(); index++) {
            Invitation invitation = invitations.get(index);
            List<Ticket> tickets = ticketsByInvitation.get(index);
            InvitationNotice.of(target, invitation, tickets, webAddress).ifPresent(notices::add);
            results.add(new IssuedInvitationResult(invitation.id().orElseThrow(), invitation.recipient().value(), tickets.size(),
                    InvitationNotice.linkOf(invitation.linkKey(), webAddress)));
        }
        return new Issued(results, notices);
    }

    private Invitation newInvitation(IssueInvitationsCommand command, Guest guest, Instant now) {
        return Invitation.issue(command.eventId(), new InvitationNumber(tokenGenerator.digits(InvitationNumber.LENGTH)), command.kind(),
                guest.recipient(), command.delivery(), guest.contact(), new InvitationLinkKey(tokenGenerator.urlSafe(InvitationLinkKey.LENGTH)), now);
    }

    private static List<InvitedPlace> placesOf(IssueInvitationsCommand command, Guest guest, InvitationEvent target) {
        if (command.quantityZoneId().isEmpty()) {
            return guest.seatIds().stream().map(target::seat).toList();
        }
        InvitedPlace place = target.unseated(command.quantityZoneId().getAsLong());
        return Stream.generate(() -> place).limit(guest.headcount()).toList();
    }

    /** "초대권 10장 발권 · ○○기업", 개별이면 "초대권 3장 발권 · 김기자 외 2명". */
    private static String summaryOf(IssueInvitationsCommand command) {
        String first = command.guests().getFirst().recipient().value();
        String recipients = command.kind() == InvitationKind.INDIVIDUAL && command.guests().size() > 1
                ? "%s 외 %d명".formatted(first, command.guests().size() - 1) : first;
        return "초대권 %d장 발권 · %s".formatted(command.ticketCount(), recipients);
    }

    /**
     * 발권한 결과.
     *
     * @param invitations 발권한 초대권
     * @param notices     보낼 링크 — 링크 복사로 전하는 초대권이면 비어 있다
     */
    record Issued(List<IssuedInvitationResult> invitations, List<SendNotificationCommand> notices) {
    }
}
