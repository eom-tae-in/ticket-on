package com.ticketon.application.checkin.port.out;

import com.ticketon.domain.checkin.TicketlessEntry;

/** 티켓 없는 입장 기록 저장소. */
public interface TicketlessEntryRepository {

    void add(TicketlessEntry entry);
}
