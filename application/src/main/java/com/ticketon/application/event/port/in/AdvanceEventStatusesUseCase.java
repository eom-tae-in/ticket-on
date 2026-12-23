package com.ticketon.application.event.port.in;

/**
 * 행사 상태 자동 전환 — 들어오는 포트. 정해진 시각 작업이 부른다. 오픈 시각이 되면 판매 중, 마지막 회차의 예매 종료가 지나면 판매 종료(판매 중단
 * 중이어도), 마지막 회차가 끝나면 행사 종료로 넘기고 끝난 시각을 남긴다(docs/04 "전환 트리거", "시간이 운영 판단을 이깁니다"). 작업이 멈췄다 다시
 * 돌면 가장 늦게 도달한 상태로 한 번에 간다.
 */
public interface AdvanceEventStatusesUseCase {

    /**
     * 행사마다 따로 처리한다 — 한 행사에서 실패해도 나머지는 처리하고, 실패한 행사는 다음 작업이 다시 시도한다.
     *
     * @throws IllegalStateException 처리하지 못한 행사가 있으면 — 나머지를 모두 처리한 뒤 실패한 행사 id와 그 원인을 담아 던진다
     */
    AdvanceEventStatusesResult advance();
}
