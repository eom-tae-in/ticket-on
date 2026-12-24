package com.ticketon.application.checkin.port.in;

import com.ticketon.domain.account.AccountRef;

/** 검표 계정 로그인. */
public interface LogInCheckinUseCase {

    /** @return 로그인할 주체 — 검표(CHECKIN) 계정 */
    AccountRef logIn(LogInCheckinCommand command);
}
