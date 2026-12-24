package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.organizer.RejectionReason;

/** 관리자가 연기 · 장소 변경을 정한다 — 권한과 조작 기록은 관리자 쪽이 맡고, 그 트랜잭션 안에서 부른다. */
public interface DecideEventChangeUseCase {

    /** @throws com.ticketon.domain.error.NotFoundException 없는 신청이면 */
    EventChangeReviewResult review(long requestId);

    /**
     * 승인 — 일정과 장소를 바꾸고, 이미 산 표에 공제 면제를 붙이고, 관객과 주최자에게 알린다.
     *
     * @throws com.ticketon.domain.error.RuleViolationException 이미 처리했으면, 그사이 옮길 수 없게 됐으면(회차가 시작함, 새 일시가 지남, 다른 회차와 겹침)
     */
    DecidedEventChangeResult approve(long requestId);

    DecidedEventChangeResult reject(long requestId, RejectionReason reason);
}
