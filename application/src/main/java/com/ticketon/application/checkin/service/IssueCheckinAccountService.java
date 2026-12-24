package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.IssueCheckinAccountUseCase;
import com.ticketon.application.checkin.port.in.IssuedCheckinAccountResult;
import com.ticketon.application.checkin.port.out.CheckinAccountRepository;
import com.ticketon.application.checkin.service.CheckinAccountEditing.NewCheckinPassword;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.common.TokenGenerator;
import com.ticketon.domain.checkin.CheckinAccount;
import com.ticketon.domain.checkin.CheckinErrorCode;
import com.ticketon.domain.checkin.CheckinLoginId;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IssueCheckinAccountService implements IssueCheckinAccountUseCase {

    private static final int LOGIN_ID_ATTEMPTS = 10;

    private final CheckinAccountEditing editing;
    private final CheckinAccountRepository accountRepository;
    private final TokenGenerator tokenGenerator;
    private final Clock clock;

    IssueCheckinAccountService(CheckinAccountEditing editing, CheckinAccountRepository accountRepository, TokenGenerator tokenGenerator,
            Clock clock) {
        this.editing = editing;
        this.accountRepository = accountRepository;
        this.tokenGenerator = tokenGenerator;
        this.clock = clock;
    }

    @Override
    @Transactional
    public IssuedCheckinAccountResult issue(ActingStaff actingStaff, long eventId) {
        StaffPermissionResult permission = editing.lockOrganizer(actingStaff);
        Event event = editing.lockEvent(permission, eventId);
        if (accountRepository.findByEventId(eventId).isPresent()) {
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_ACCOUNT_ALREADY_ISSUED, "행사 " + eventId);
        }
        NewCheckinPassword password = editing.newPassword();
        CheckinAccount account = accountRepository.add(CheckinAccount.issue(eventId, unusedLoginId(), password.hash()));
        editing.finish(event, permission, account, "검표 계정 만들기 · " + account.loginId().value(), clock.instant());
        return new IssuedCheckinAccountResult(account.loginId().value(), password.value());
    }

    /** 확인과 저장 사이에 다른 행사가 같은 아이디를 가져가면 유일 제약이 막는다 — 다시 누르면 된다. */
    private CheckinLoginId unusedLoginId() {
        for (int attempt = 0; attempt < LOGIN_ID_ATTEMPTS; attempt++) {
            CheckinLoginId loginId = CheckinLoginId.issue(tokenGenerator.digits(CheckinLoginId.DIGIT_COUNT));
            if (!accountRepository.existsByLoginId(loginId)) {
                return loginId;
            }
        }
        throw new IllegalStateException("쓰지 않은 검표 아이디를 찾지 못했습니다");
    }
}
