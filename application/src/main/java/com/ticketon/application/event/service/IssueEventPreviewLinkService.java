package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.EventPreviewLinkResult;
import com.ticketon.application.event.port.in.IssueEventPreviewLinkCommand;
import com.ticketon.application.event.port.in.IssueEventPreviewLinkUseCase;
import com.ticketon.application.event.port.out.EventPreviewTokenRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.common.TokenGenerator;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPreviewToken;
import com.ticketon.domain.organizer.StaffAction;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 미리보기 링크 발급 — 권한과 행사를 확인하고, 있으면 그 열쇠를, 없으면 새 열쇠를 저장해 돌려준다. 행사는 고치지 않으므로 잠그지 않는다. */
@Service
public class IssueEventPreviewLinkService implements IssueEventPreviewLinkUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final EventRepository eventRepository;
    private final EventPreviewTokenRepository previewTokenRepository;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    public IssueEventPreviewLinkService(CheckStaffPermissionUseCase checkStaffPermissionUseCase, EventRepository eventRepository,
            EventPreviewTokenRepository previewTokenRepository, TokenGenerator tokenGenerator, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.eventRepository = eventRepository;
        this.previewTokenRepository = previewTokenRepository;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    @Override
    @Transactional
    public EventPreviewLinkResult issue(IssueEventPreviewLinkCommand command) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(command.actingStaff(), StaffAction.EDIT_EVENT));
        long eventId = command.eventId();
        Event event = eventRepository.findById(eventId)
                .filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND,
                        "행사 " + eventId + ", 주최자 " + permission.organizerId()));
        EventPreviewToken newToken = new EventPreviewToken(tokenGenerator.urlSafe(EventPreviewToken.LENGTH));
        return new EventPreviewLinkResult(event.publicAddress(), previewTokenRepository.findOrAdd(eventId, newToken, clock.instant()));
    }
}
