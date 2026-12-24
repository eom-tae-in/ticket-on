package com.ticketon.application.admin.port.in;

import com.ticketon.application.booking.port.in.BookingForAdminResult;
import com.ticketon.domain.booking.CancellationInquiry;
import java.util.Optional;

/**
 * 관리자가 보는 예매 건.
 *
 * @param audienceEmail  예매자 이메일. 탈퇴했으면 null
 * @param waitingInquiry 처리하지 않은 대신 취소 문의
 */
public record AdminBookingResult(BookingForAdminResult booking, String audienceEmail, Optional<CancellationInquiry> waitingInquiry) {
}
