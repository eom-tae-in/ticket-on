package com.ticketon.application.checkin.port.in;

/** 수동 검색으로 찾은 표의 입장 처리 — QR 스캔과 똑같이 판정하고 기록한다. 검표 수단만 다르다. */
public interface EnterFoundTicketUseCase {

    EntryJudgementResult enter(EnterFoundTicketCommand command);
}
