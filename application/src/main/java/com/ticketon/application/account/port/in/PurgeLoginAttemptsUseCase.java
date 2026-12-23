package com.ticketon.application.account.port.in;

/**
 * 오래된 로그인 시도 기록 지우기 — 들어오는 포트. 접속 주소가 들어 있는 기록이라 마지막 시도에서 하루가 지나면 지운다(docs/99 C "로그인 시도 제한").
 */
public interface PurgeLoginAttemptsUseCase {

    /** @return 지운 기록 수 */
    int purgeLoginAttempts();
}
