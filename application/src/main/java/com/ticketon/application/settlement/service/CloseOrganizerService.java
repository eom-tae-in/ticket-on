package com.ticketon.application.settlement.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.port.out.OrganizerStaffRepository;
import com.ticketon.application.organizer.service.LockedOrganizer;
import com.ticketon.application.settlement.port.in.CloseOrganizerUseCase;
import com.ticketon.application.settlement.port.in.OrganizerClosingResult;
import com.ticketon.application.settlement.port.out.OrganizerClosingQueryPort;
import com.ticketon.domain.organizer.Organizer;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffMembership;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link CloseOrganizerUseCase} 구현. 주최자 줄을 잠근 뒤에 행사와 미수금을 센다 — 행사를 만들거나 판매를 시작하는 흐름과 초대 수락, 정산 완료도 이
 * 줄을 잠그므로, 세고 나서 행사 · 운영자 · 미수금이 생기지 않는다.
 */
@Service
public class CloseOrganizerService implements CloseOrganizerUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final OrganizerRepository organizerRepository;
    private final OrganizerStaffRepository staffRepository;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerClosingQueryPort closingQueryPort;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    public CloseOrganizerService(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            RecordStaffOperationUseCase recordStaffOperationUseCase, OrganizerRepository organizerRepository,
            OrganizerStaffRepository staffRepository, StaffAccountRepository staffAccountRepository,
            OrganizerClosingQueryPort closingQueryPort, SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.organizerRepository = organizerRepository;
        this.staffRepository = staffRepository;
        this.staffAccountRepository = staffAccountRepository;
        this.closingQueryPort = closingQueryPort;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizerClosingResult getClosing(ActingStaff actingStaff) {
        return closingOf(checkStaffPermissionUseCase.check(permissionQuery(actingStaff)).organizerId());
    }

    @Override
    @Transactional
    public void close(ActingStaff actingStaff) {
        LockedOrganizer locked = LockedOrganizer.lock(checkStaffPermissionUseCase, staffAccountRepository,
                organizerRepository, permissionQuery(actingStaff));
        Instant now = clock.instant();
        StaffPermissionResult permission = locked.permission();
        long organizerId = permission.organizerId();
        long ownerStaffAccountId = permission.staffAccountId();
        Organizer organizer = locked.organizer();
        OrganizerClosingResult closing = closingOf(organizerId);
        organizer.close(!closing.unsettledEvents().isEmpty(), closing.openReceivable().won() > 0);
        List<StaffMembership> ended = staffRepository.findByOrganizerId(organizerId)
                .endAllByClosing(ownerStaffAccountId, now);
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission,
                StaffOperationTargetKind.ORGANIZER, organizerId, "주최자 닫기", now));
        organizerRepository.saveClosing(organizer, now);
        ended.forEach(staffRepository::saveEnded);
        ended.stream().filter(membership -> membership.staffAccountId() != ownerStaffAccountId)
                .map(membership -> staffAccountRepository.findById(membership.staffAccountId()).orElseThrow())
                .forEach(operator -> sendNotificationUseCase.send(
                        OrganizerClosedNotice.commandFor(organizer.name(), operator.personalInformation().email())));
    }

    private OrganizerClosingResult closingOf(long organizerId) {
        return new OrganizerClosingResult(closingQueryPort.unsettledEventsOf(organizerId),
                closingQueryPort.openReceivableOf(organizerId));
    }

    private static CheckStaffPermissionQuery permissionQuery(ActingStaff actingStaff) {
        return new CheckStaffPermissionQuery(actingStaff, StaffAction.CLOSE_ORGANIZER);
    }
}
