package com.ticketon.domain.invitation;

import java.util.OptionalLong;

/**
 * 초대권 티켓 한 장의 자리.
 *
 * @param zoneId 구역
 * @param seatId 지정석이면 좌석. 수량형이면 비어 있다
 */
public record InvitedPlace(long zoneId, OptionalLong seatId) {

    public static InvitedPlace seat(long zoneId, long seatId) {
        return new InvitedPlace(zoneId, OptionalLong.of(seatId));
    }

    public static InvitedPlace unseated(long zoneId) {
        return new InvitedPlace(zoneId, OptionalLong.empty());
    }
}
