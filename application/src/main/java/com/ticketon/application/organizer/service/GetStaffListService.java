package com.ticketon.application.organizer.service;

import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.GetStaffListQuery;
import com.ticketon.application.organizer.port.in.GetStaffListUseCase;
import com.ticketon.application.organizer.port.in.StaffListResult;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.StaffListQueryPort;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffRole;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영진 목록 조회 — 그 주최자의 운영진인지 확인한 뒤, 읽기 전용이라 도메인을 거치지 않고 조회 포트가 돌려준 칸을 옮긴다. 이메일과 답을 기다리는
 * 초대는 소유자에게만 담는다. 보기만 하므로
 * 조작 기록을 남기지 않는다.
 */
@Service
public class GetStaffListService implements GetStaffListUseCase {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final StaffListQueryPort staffListQueryPort;
    private final Clock clock;

    public GetStaffListService(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            StaffListQueryPort staffListQueryPort, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.staffListQueryPort = staffListQueryPort;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public StaffListResult getStaffList(GetStaffListQuery query) {
        StaffPermissionResult permission = checkStaffPermissionUseCase.check(
                new CheckStaffPermissionQuery(query.actingStaff(), StaffAction.VIEW_STAFF));
        boolean owner = permission.role() == StaffRole.OWNER;
        return new StaffListResult(membersOf(permission.organizerId(), owner),
                owner ? invitationsOf(permission.organizerId()) : List.of());
    }

    private List<StaffListResult.Member> membersOf(long organizerId, boolean owner) {
        return staffListQueryPort.currentStaffOf(organizerId).stream()
                .map(member -> new StaffListResult.Member(member.staffAccountId(), member.nickname(),
                        owner ? Optional.of(member.email()) : Optional.empty(), member.role(), member.since()))
                .toList();
    }

    private List<StaffListResult.Invitation> invitationsOf(long organizerId) {
        return staffListQueryPort.awaitingInvitationsOf(organizerId, clock.instant()).stream()
                .map(invitation -> new StaffListResult.Invitation(invitation.invitationId(), invitation.inviteeEmail(),
                        invitation.invitedAt(), invitation.expiresAt()))
                .toList();
    }
}
