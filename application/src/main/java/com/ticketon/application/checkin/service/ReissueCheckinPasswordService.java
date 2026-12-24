package com.ticketon.application.checkin.service;

import com.ticketon.application.account.port.out.LoginAttemptRepository;
import com.ticketon.application.account.port.out.SessionTerminationPort;
import com.ticketon.application.checkin.port.in.IssuedCheckinAccountResult;
import com.ticketon.application.checkin.port.in.ReissueCheckinPasswordCommand;
import com.ticketon.application.checkin.port.in.ReissueCheckinPasswordUseCase;
import com.ticketon.application.checkin.port.out.CheckinAccountRepository;
import com.ticketon.application.checkin.service.CheckinAccountEditing.NewCheckinPassword;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.checkin.CheckinAccount;
import com.ticketon.domain.checkin.CheckinErrorCode;
import com.ticketon.domain.checkin.CheckinHours;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호를 바꾸고 로그인된 기기를 모두 끊는다. 여러 번 틀려 막힌 기록도 지운다 — 입구에서 비밀번호를 몰라 막힌 태블릿이 새 비밀번호로 바로 들어온다.
 */
@Service
public class ReissueCheckinPasswordService implements ReissueCheckinPasswordUseCase {

    private final CheckinAccountEditing editing;
    private final CheckinAccountRepository accountRepository;
    private final EventScheduleRepository scheduleRepository;
    private final SessionTerminationPort sessionTerminationPort;
    private final LoginAttemptRepository loginAttemptRepository;
    private final Clock clock;

    ReissueCheckinPasswordService(CheckinAccountEditing editing, CheckinAccountRepository accountRepository,
            EventScheduleRepository scheduleRepository, SessionTerminationPort sessionTerminationPort,
            LoginAttemptRepository loginAttemptRepository, Clock clock) {
        this.editing = editing;
        this.accountRepository = accountRepository;
        this.scheduleRepository = scheduleRepository;
        this.sessionTerminationPort = sessionTerminationPort;
        this.loginAttemptRepository = loginAttemptRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public IssuedCheckinAccountResult reissue(ReissueCheckinPasswordCommand command) {
        Instant now = clock.instant();
        StaffPermissionResult permission = editing.lockOrganizer(command.actingStaff());
        Event event = editing.lockEvent(permission, command.eventId());
        CheckinAccount account = accountRepository.findByEventId(command.eventId())
                .orElseThrow(() -> new RuleViolationException(CheckinErrorCode.CHECKIN_ACCOUNT_NOT_ISSUED, "행사 " + command.eventId()));
        if (!command.disconnectConfirmed() && hasSessionToday(event, now)) {
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_DISCONNECT_NOT_CONFIRMED, "행사 " + command.eventId());
        }
        NewCheckinPassword password = editing.newPassword();
        account.reissuePassword(password.hash());
        accountRepository.update(account);
        editing.finish(event, permission, account, "검표 계정 비밀번호 재발급", now);
        loginAttemptRepository.deleteAllOf(AccountKind.CHECKIN, account.loginId().value());
        sessionTerminationPort.terminateAllSessions(AccountRef.of(AccountKind.CHECKIN, account.id().orElseThrow()));
        return new IssuedCheckinAccountResult(account.loginId().value(), password.value());
    }

    private boolean hasSessionToday(Event event, Instant now) {
        return scheduleRepository.findByEventId(event.id().orElseThrow())
                .map(schedule -> new CheckinHours(event, schedule).hasSessionToday(now))
                .orElse(false);
    }
}
