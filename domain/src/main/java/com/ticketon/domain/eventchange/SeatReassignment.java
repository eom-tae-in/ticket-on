package com.ticketon.domain.eventchange;

/** 티켓 하나가 옮겨 가는 자리. */
public record SeatReassignment(long ticketId, long oldSeatId, long newSeatId) {
}
