package com.ticketon.application.event.service;

import com.ticketon.application.event.port.out.EventTicketHistoryPort;

/** 표가 있는지를 테스트가 정한다. */
final class FakeEventTicketHistory implements EventTicketHistoryPort {

    boolean invited;

    @Override
    public boolean hadTicket(long eventId) {
        return invited;
    }

    @Override
    public boolean hasLiveInvitation(long eventId) {
        return invited;
    }

    @Override
    public boolean isBeingBooked(long eventId) {
        return false;
    }
}
