package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;

/** 배치가 다른 장소로 옮길 때의 새 배치도(docs/04 "배치가 다르면") — 운영진 누구나. 초안에 그리고, 승인되기 전에는 지금 배치도가 그대로다. */
public interface DrawNewFloorPlanUseCase {

    /**
     * 그리기 시작한다 — 지금 배치도를 복사한 초안을 만든다. 고치던 초안이 있으면 그것을 이어서 쓴다.
     *
     * @return 초안 행사 id — 행사 만들기의 배치도 편집으로 고친다
     * @throws com.ticketon.domain.error.RuleViolationException 첫 회차가 이미 시작했으면
     */
    long start(ActingStaff actingStaff, long eventId);

    /** 고치는 중인 배치도와 재배정 안. */
    NewFloorPlanResult preview(ActingStaff actingStaff, long eventId);
}
