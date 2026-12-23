package com.ticketon.application.inventory.port.out;

import com.ticketon.application.inventory.query.ZoneRemainingSeats;
import java.util.Collection;
import java.util.List;

/**
 * 잔여 조회 — 나가는 포트. 공개 목록과 상세는 누구나 열어 자주 읽는데 회차마다 좌석이 천 줄까지 있어, 재고 줄을 옮기지 않고 DB에서 세어 온다.
 */
public interface RemainingSeatsQueryPort {

    /**
     * 그 회차들의 구역마다 잔여. 세는 법은 도메인과 같다({@code SessionInventory#remainingSeatsIn}).
     *
     * @return 자리가 있는 구역만 — 좌석을 하나도 배정하지 않은 지정형 구역은 없다
     */
    List<ZoneRemainingSeats> remainingIn(Collection<Long> sessionIds);
}
