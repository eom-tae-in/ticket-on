package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.TurnApplicationIntoReopeningUseCase;
import com.ticketon.application.organizer.port.out.OrganizerApplicationRepository;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.organizer.Organizer;
import com.ticketon.domain.organizer.OrganizerApplication;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** {@link TurnApplicationIntoReopeningUseCase} 구현. */
@Service
public class TurnApplicationIntoReopeningService implements TurnApplicationIntoReopeningUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerApplicationRepository applicationRepository;
    private final OrganizerRepository organizerRepository;
    private final AdminOperationRecorder operationRecorder;
    private final Clock clock;

    public TurnApplicationIntoReopeningService(AdminAccountRepository adminAccountRepository,
            OrganizerApplicationRepository applicationRepository, OrganizerRepository organizerRepository,
            AdminOperationRecorder operationRecorder, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.applicationRepository = applicationRepository;
        this.organizerRepository = organizerRepository;
        this.operationRecorder = operationRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void turnIntoReopening(AccountRef reviewer, long applicationId, long closedOrganizerId) {
        AdminAccount admin = ReviewingAdmin.of(adminAccountRepository, reviewer);
        admin.requirePermission(AdminAction.REVIEW_ORGANIZER_APPLICATION);
        OrganizerApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.APPLICATION_NOT_FOUND, "신청서 " + applicationId));
        Organizer closedOrganizer = organizerRepository.findByIdForKeyShare(closedOrganizerId)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.ORGANIZER_NOT_CLOSED,
                        "주최자 " + closedOrganizerId));
        application.turnIntoReopening(closedOrganizer);
        applicationRepository.saveTurnedIntoReopening(application);
        operationRecorder.record(AdminOperationRecord.applicationTurnedIntoReopening(admin.accountRef(), applicationId,
                application.form().name(), closedOrganizer.name(), clock.instant()));
    }
}
