package com.ticketon.application.checkin.service;

import com.ticketon.application.account.port.out.PasswordHashPort;
import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.service.EventEditingLocks;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.domain.account.NewPassword;
import com.ticketon.domain.account.PasswordHash;
import com.ticketon.domain.checkin.CheckinAccount;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** 검표 계정 만들기와 재발급이 함께 쓰는 앞뒤 — 권한 확인과 행사 줄 잠금, 새 비밀번호, 조작 기록. 부르는 쪽의 트랜잭션 안에서 돈다. */
@Component
class CheckinAccountEditing {

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final PasswordHashPort passwordHashPort;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    CheckinAccountEditing(CheckStaffPermissionUseCase checkStaffPermissionUseCase, RecordStaffOperationUseCase recordStaffOperationUseCase,
            StaffAccountRepository staffAccountRepository, OrganizerRepository organizerRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, PasswordHashPort passwordHashPort, TokenGenerator tokenGenerator, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.passwordHashPort = passwordHashPort;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    StaffPermissionResult lockOrganizer(ActingStaff actingStaff) {
        return EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase, staffAccountRepository, organizerRepository,
                new CheckStaffPermissionQuery(actingStaff, StaffAction.MANAGE_CHECKIN_ACCOUNTS));
    }

    /** 같은 행사의 만들기와 재발급은 행사 줄에서 차례로 처리된다. */
    Event lockEvent(StaffPermissionResult permission, long eventId) {
        return EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, eventId, clock);
    }

    NewCheckinPassword newPassword() {
        NewPassword password = new NewPassword(tokenGenerator.digits(CheckinAccount.PASSWORD_DIGIT_COUNT));
        return new NewCheckinPassword(password.value(), passwordHashPort.hash(password));
    }

    void finish(Event event, StaffPermissionResult permission, CheckinAccount account, String summary, Instant now) {
        event.changeCheckinAccount(now);
        eventRepository.save(event);
        recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission, StaffOperationTargetKind.CHECKIN_ACCOUNT,
                account.id().orElseThrow(), summary, now));
    }

    record NewCheckinPassword(String value, PasswordHash hash) {

        @Override
        public String toString() {
            return "NewCheckinPassword[****]";
        }
    }
}
