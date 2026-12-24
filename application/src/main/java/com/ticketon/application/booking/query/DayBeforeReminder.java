package com.ticketon.application.booking.query;

import java.util.List;

/**
 * 보낼 공연 전날 리마인더 하나.
 *
 * @param bookingIds 그 회차의 유효한 표가 든 예매 건
 */
public record DayBeforeReminder(long eventId, long sessionId, long audienceAccountId, List<Long> bookingIds) {

    public DayBeforeReminder {
        bookingIds = List.copyOf(bookingIds);
    }
}
