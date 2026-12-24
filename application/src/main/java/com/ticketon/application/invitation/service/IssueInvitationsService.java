package com.ticketon.application.invitation.service;

import com.ticketon.application.invitation.port.in.IssueInvitationsCommand;
import com.ticketon.application.invitation.port.in.IssueInvitationsUseCase;
import com.ticketon.application.invitation.port.in.IssuedInvitationResult;
import com.ticketon.application.invitation.service.InvitationIssuer.Issued;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import java.util.List;
import org.springframework.stereotype.Service;

/** 초대권 발권 — 발권이 커밋된 뒤에 링크를 보낸다. 보내는 동안 행사 줄을 쥐지 않고, 되돌아간 발권의 링크가 나가지 않는다. */
@Service
public class IssueInvitationsService implements IssueInvitationsUseCase {

    private final InvitationIssuer issuer;
    private final SendNotificationUseCase sendNotificationUseCase;

    IssueInvitationsService(InvitationIssuer issuer, SendNotificationUseCase sendNotificationUseCase) {
        this.issuer = issuer;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @Override
    public List<IssuedInvitationResult> issue(IssueInvitationsCommand command) {
        Issued issued = issuer.issue(command);
        issued.notices().forEach(sendNotificationUseCase::send);
        return issued.invitations();
    }
}
