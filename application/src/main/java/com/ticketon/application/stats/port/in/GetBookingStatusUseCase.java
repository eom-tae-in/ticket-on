package com.ticketon.application.stats.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;

/** 예매 현황(docs/11 "예매 현황" · "통계 — 연령대") — 운영진만 본다. */
public interface GetBookingStatusUseCase {

    BookingStatusResult get(ActingStaff actingStaff, long eventId);
}
