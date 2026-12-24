package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.ConfirmDirectNoticeCommand;
import com.ticketon.application.invitation.port.in.ConfirmDirectNoticeUseCase;
import com.ticketon.application.invitation.port.out.DirectInvitationNoticeRepository;
import com.ticketon.application.invitation.port.out.InvitationRepository;
import com.ticketon.application.invitation.service.InvitationEditing.Locked;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.invitation.DirectInvitationNotice;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationErrorCode;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 직접 알렸다고 하기 — 알린 때를 적고 조작 기록을 남긴다. */
@Service
public class ConfirmDirectNoticeService implements ConfirmDirectNoticeUseCase {

    private final InvitationEditing editing;
    private final DirectInvitationNoticeRepository noticeRepository;
    private final InvitationRepository invitationRepository;
    private final Clock clock;

    ConfirmDirectNoticeService(InvitationEditing editing, DirectInvitationNoticeRepository noticeRepository,
            InvitationRepository invitationRepository, Clock clock) {
        this.editing = editing;
        this.noticeRepository = noticeRepository;
        this.invitationRepository = invitationRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void confirm(ConfirmDirectNoticeCommand command) {
        Locked locked = editing.lock(command.actingStaff(), command.eventId());
        DirectInvitationNotice notice = noticeRepository.findById(command.noticeId()).orElseThrow(() -> notFound(command));
        Invitation invitation = invitationRepository.findById(notice.invitationId())
                .filter(found -> found.eventId() == command.eventId())
                .orElseThrow(() -> notFound(command));
        if (notice.confirmedAt().isPresent()) {
            return;
        }
        Instant now = clock.instant();
        notice.confirm(now);
        noticeRepository.update(notice);
        editing.record(locked, "초대권 직접 알림 · " + invitation.recipient(), now);
    }

    private static NotFoundException notFound(ConfirmDirectNoticeCommand command) {
        return new NotFoundException(InvitationErrorCode.DIRECT_NOTICE_NOT_FOUND, "행사 " + command.eventId() + ", 기록 " + command.noticeId());
    }
}
