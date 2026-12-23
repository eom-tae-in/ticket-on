package com.ticketon.application.booking.port.out;

import com.ticketon.domain.booking.SeatHold;
import java.util.Optional;

/**
 * 선점 저장소 — 나가는 포트. 자리(좌석 상태 · 선점 수)는 재고가 갖는다({@link com.ticketon.application.inventory.port.out.SeatHoldingPort}) — 부르는
 * 흐름이 같은 트랜잭션에서 함께 바꾼다.
 * <p>
 * <b>잠금 — 관객 계정 줄 → 행사 줄의 외래 키 확인 잠금(둘 다 새로 시작할 때만) → 선점 줄 → 재고 줄 → 조기예매 줄이다.</b>
 */
public interface SeatHoldRepository {

    /**
     * 새 선점을 저장한다.
     *
     * @return id가 붙은 선점
     * @throws IllegalArgumentException 이미 저장된 선점이면
     */
    SeatHold add(SeatHold newHold);

    /** 선점의 상태 · 타이머 · 담긴 티켓 · 남은 몫을 지금 값으로 쓴다. 고른 회차는 바뀌지 않는다. */
    void update(SeatHold hold);

    /** 여러 문장으로 읽는다 — 스냅숏 하나(REPEATABLE READ)인 트랜잭션에서 부른다. */
    Optional<SeatHold> findById(long holdId);

    /** 선점 줄을 FOR UPDATE로 잠그고 읽는다 — 같은 선점의 요청(좌석을 빠르게 두 번 누름)과 만료 정리가 차례로 처리된다. */
    Optional<SeatHold> findByIdForUpdate(long holdId);

    /** 그 관객이 그 행사에서 가진, 끝나지 않은 선점을 잠그고 읽는다. 시간이 끝났는데 아직 정리하지 않은 것도 나온다. */
    Optional<SeatHold> findActiveForUpdate(long eventId, long audienceAccountId);
}
