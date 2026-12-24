package com.ticketon.application.admin.query;

import com.ticketon.domain.booking.BookingNumber;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 관리자가 찾은 예매 건 한 줄.
 *
 * @param audienceEmail 예매자 이메일. 탈퇴했으면 null
 * @param firstDate     가장 이른 관람일
 * @param liveTickets   취소되지 않은 티켓 수
 */
public record FoundBooking(long bookingId, BookingNumber number, String eventTitle, String audienceEmail, LocalDate firstDate, int tickets,
        int liveTickets, Instant bookedAt) {
}
