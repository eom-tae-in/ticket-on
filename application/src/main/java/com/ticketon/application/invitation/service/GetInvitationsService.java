package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.GetInvitationsQuery;
import com.ticketon.application.invitation.port.in.GetInvitationsUseCase;
import com.ticketon.application.invitation.port.in.InvitationListResult;
import com.ticketon.application.invitation.port.in.InvitationListResult.DirectNoticeLine;
import com.ticketon.application.invitation.port.in.InvitationListResult.InvitationLine;
import com.ticketon.application.invitation.port.in.InvitationListResult.TicketLine;
import com.ticketon.application.invitation.port.out.DirectInvitationNoticeRepository;
import com.ticketon.application.invitation.port.out.InvitationRepository;
import com.ticketon.application.invitation.service.InvitationTickets.Shown;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.invitation.DirectInvitationNotice;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellation;
import com.ticketon.domain.ticket.TicketDisplay;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 초대권 목록 — 초대권 · 티켓 · 직접 알려야 할 초대권을 스냅숏 하나로 읽는다. 작성 중인 행사는 초대권이 없어 빈 목록이다. */
@Service
public class GetInvitationsService implements GetInvitationsUseCase {

    private final InvitationEditing editing;
    private final InvitationRepository invitationRepository;
    private final DirectInvitationNoticeRepository noticeRepository;
    private final InvitationTickets invitationTickets;
    private final WebAddress webAddress;
    private final Clock clock;

    GetInvitationsService(InvitationEditing editing, InvitationRepository invitationRepository, DirectInvitationNoticeRepository noticeRepository,
            InvitationTickets invitationTickets, WebAddress webAddress, Clock clock) {
        this.editing = editing;
        this.invitationRepository = invitationRepository;
        this.noticeRepository = noticeRepository;
        this.invitationTickets = invitationTickets;
        this.webAddress = webAddress;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public InvitationListResult get(GetInvitationsQuery query) {
        editing.requireStaffOf(query.actingStaff(), query.eventId());
        List<Invitation> invitations = invitationRepository.findByEventId(query.eventId(), query.recipientKeyword());
        return new InvitationListResult(invitations.isEmpty() ? List.of() : linesOf(query.eventId(), invitations), noticesOf(query.eventId()));
    }

    private List<InvitationLine> linesOf(long eventId, List<Invitation> invitations) {
        Shown shown = invitationTickets.read(eventId, invitations.stream().map(invitation -> invitation.id().orElseThrow()).toList());
        Instant now = clock.instant();
        return invitations.stream().map(invitation -> lineOf(shown, invitation, now)).toList();
    }

    private InvitationLine lineOf(Shown shown, Invitation invitation, Instant now) {
        long invitationId = invitation.id().orElseThrow();
        return new InvitationLine(invitationId, invitation.kind(), invitation.recipient().value(), invitation.delivery(),
                invitation.contact(), InvitationNotice.linkOf(invitation.linkKey(), webAddress), invitation.issuedAt(),
                shown.sessionsOf(invitationId), shown.of(invitationId).stream().map(ticket -> ticketOf(shown, ticket, now)).toList());
    }

    private static TicketLine ticketOf(Shown shown, Ticket ticket, Instant now) {
        TicketDisplay display = shown.displayOf(ticket, now);
        return new TicketLine(ticket.id().orElseThrow(), shown.labelOf(ticket), display.status(), display.label(),
                ticket.cancellation().map(TicketCancellation::cancelledAt));
    }

    private List<DirectNoticeLine> noticesOf(long eventId) {
        List<DirectInvitationNotice> notices = noticeRepository.findUnconfirmedByEventId(eventId);
        Map<Long, Invitation> invitations = invitationRepository
                .findByIds(notices.stream().map(DirectInvitationNotice::invitationId).distinct().toList()).stream()
                .collect(Collectors.toMap(invitation -> invitation.id().orElseThrow(), Function.identity()));
        return notices.stream()
                .map(notice -> new DirectNoticeLine(notice.id().orElseThrow(), invitations.get(notice.invitationId()).recipient().value(),
                        notice.summary(), notice.createdAt()))
                .toList();
    }
}
