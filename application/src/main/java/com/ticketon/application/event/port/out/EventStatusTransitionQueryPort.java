package com.ticketon.application.event.port.out;

import java.util.List;

/** 시간이 상태를 바꿀 수 있는 행사를 찾는다 — 상태 자동 전환 작업이 쓴다(docs/04 "전환 트리거"). */
public interface EventStatusTransitionQueryPort {

    /** 지우지 않은 행사 가운데 판매 대기 · 판매 중 · 판매 중단 · 판매 종료인 것의 id, id 순서. 때가 됐는지는 일정을 읽어 행사가 판정한다. */
    List<Long> findEventIdsMovingWithTime();
}
