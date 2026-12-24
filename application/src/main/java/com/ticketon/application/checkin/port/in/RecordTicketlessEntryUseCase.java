package com.ticketon.application.checkin.port.in;

/** [티켓 없이 입장 처리] — 못 찾은 관객을 들여보내고 오늘 회차에 남긴다. 운영진만 한다. */
public interface RecordTicketlessEntryUseCase {

    void record(RecordTicketlessEntryCommand command);
}
