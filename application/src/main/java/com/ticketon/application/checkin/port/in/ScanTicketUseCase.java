package com.ticketon.application.checkin.port.in;

/** QR 스캔 — 판정하고, 통과면 입장을 기록한다. 이미 입장한 티켓은 경고만 하고 기록하지 않는다. */
public interface ScanTicketUseCase {

    EntryJudgementResult scan(ScanTicketCommand command);
}
