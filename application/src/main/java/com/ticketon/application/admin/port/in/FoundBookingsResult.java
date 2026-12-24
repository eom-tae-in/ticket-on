package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.FoundBooking;
import java.util.List;

/**
 * 예매 찾기 결과.
 *
 * @param more 다 보이지 못할 만큼 많은지
 */
public record FoundBookingsResult(List<FoundBooking> bookings, boolean more) {
}
