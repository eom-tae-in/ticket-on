package com.ticketon.application.checkin.port.in;

/** 검표 계정 비밀번호 재발급 — 로그인된 기기가 모두 끊긴다. */
public interface ReissueCheckinPasswordUseCase {

    IssuedCheckinAccountResult reissue(ReissueCheckinPasswordCommand command);
}
