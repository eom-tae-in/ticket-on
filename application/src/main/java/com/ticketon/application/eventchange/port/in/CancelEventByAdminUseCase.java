package com.ticketon.application.eventchange.port.in;

import java.util.Optional;

/**
 * 관리자의 행사 강제 취소(docs/01 "정지 4단계" 3단계). 환불, 배상, 관객 알림은 주최자 귀책의 행사 취소와 같고 주최자 이력에만 관리자 강제로 남는다. 권한과
 * 조작 기록은 관리자 쪽이 맡고, 그 트랜잭션 안에서 부른다.
 */
public interface CancelEventByAdminUseCase {

    /**
     * @param includingPast 지난 회차도 취소하고 환불할지 — 공연이 열리지 않았을 때
     * @return 취소한 것. 취소할 회차가 없으면 비어 있다
     */
    Optional<CancellationResult> cancel(long eventId, boolean includingPast);

    /** 취소하면 환불받을 사람 수 — 누르기 전에 보여 준다. */
    int countBookers(long eventId, boolean includingPast);
}
