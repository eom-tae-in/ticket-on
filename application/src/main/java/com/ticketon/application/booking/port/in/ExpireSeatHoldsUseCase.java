package com.ticketon.application.booking.port.in;

/**
 * 시간이 끝난 선점 정리 — 들어오는 포트. 정해진 시각 작업이 부른다. 브라우저를 닫고 사라진 관객의 자리를 빈자리로 되돌린다(docs/06 "표시와 만료").
 * 조기예매 사용 수는 줄이지 않는다(docs/05 "소진되면 영구 마감"). 결제창을 연 선점은 건드리지 않는다 — 돈을 받았으면 좌석은 반드시 준다.
 */
public interface ExpireSeatHoldsUseCase {

    /**
     * 선점마다 따로 처리한다 — 하나가 실패해도 나머지는 풀고, 실패한 선점은 다음 작업이 다시 시도한다.
     *
     * @throws IllegalStateException 처리하지 못한 선점이 있으면 — 나머지를 모두 처리한 뒤 실패한 선점 id와 그 원인을 담아 던진다
     */
    ExpireSeatHoldsResult expire();
}
