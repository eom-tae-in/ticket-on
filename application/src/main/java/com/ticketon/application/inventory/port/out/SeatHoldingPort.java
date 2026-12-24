package com.ticketon.application.inventory.port.out;

import com.ticketon.domain.inventory.SeatStock;
import java.util.List;
import java.util.Set;

/**
 * 관객의 선점이 자리를 잡고 · 풀고 · 파는 나가는 포트. <b>모두 조건부 갱신이다</b> — 읽고 판단한 뒤 쓰지 않고, 갱신 문장의 조건이 판단한다. 두 사람이 같은
 * 자리를 누르면 먼저 도달한 쪽이 갖고, 진 쪽은 조건이 어긋나 아무것도 바꾸지 못한다(docs/06 "두 사람이 동시에 같은 자리를 눌렀다면").
 * <p>
 * 부르는 유스케이스의 트랜잭션 안에서 돈다. 여러 회차 · 구역을 잡을 때는 부르는 쪽이 회차 id 순서로 부른다 — 서로 다른 순서로 잡으면 교착한다.
 */
public interface SeatHoldingPort {

    /**
     * 빈자리인 좌석들을 그 선점으로 잡는다. <b>하나라도 못 잡으면 하나도 잡지 않는다</b>. 그 선점이 이미 잡은 좌석은 잡은 것으로 본다.
     *
     * @return 잡지 못한 좌석의 지금 재고 — 좌석 id 순. 비어 있으면 모두 잡았다
     * @throws IllegalArgumentException 그 회차에 재고가 없는 좌석이 있으면 — 하나도 잡지 않는다
     */
    List<SeatStock> holdSeats(long sessionId, Set<Long> seatIds, long holdId);

    /** 그 선점이 잡은 좌석 하나를 푼다. @return 풀었는지 — 그 선점이 잡은 좌석이 아니면 false */
    boolean releaseSeat(long sessionId, long seatId, long holdId);

    /** 그 선점이 잡은 좌석을 모두 푼다. @return 푼 좌석 수 */
    int releaseSeats(long holdId);

    /** 그 선점이 잡은 좌석을 그 티켓으로 판다. @return 팔았는지 — 그 선점이 잡은 좌석이 아니면 false */
    boolean sellSeat(long sessionId, long seatId, long holdId, long ticketId);

    /** 수량형 구역에서 자리를 잡는다 — 잔여가 count 이상일 때만. @return 잡았는지 */
    boolean holdQuantity(long sessionId, long zoneId, int count);

    /** 잡은 자리를 푼다 — 선점 수가 count 이상일 때만. @return 풀었는지 */
    boolean releaseQuantity(long sessionId, long zoneId, int count);

    /** 잡은 자리를 판다 — 선점 수에서 판매 수로 옮긴다. @return 팔았는지 */
    boolean sellQuantity(long sessionId, long zoneId, int count);

    /**
     * 그 회차의 재고 줄을 좌석 · 구역 id 순서로 미리 잠근다. 새 자리를 팔고 옛 자리를 푸는 변경이 여러 줄을 오가며 고쳐도 다른 흐름과 서로 기다리지 않게
     * 한다 — 회차 id 순서로 부른 뒤 고친다.
     */
    void lock(long sessionId, Set<Long> seatIds, Set<Long> quantityZoneIds);

    /** 취소된 티켓이 산 좌석을 빈자리로 돌린다 — 바로 다시 팔린다(docs/08 "취소 직후"). @return 돌렸는지 — 그 티켓이 산 좌석이 아니면 false */
    boolean returnSoldSeat(long sessionId, long seatId, long ticketId);

    /** 취소된 티켓이 산 수량형 자리를 돌린다 — 판매 수가 count 이상일 때만. @return 돌렸는지 */
    boolean returnSoldQuantity(long sessionId, long zoneId, int count);
}
