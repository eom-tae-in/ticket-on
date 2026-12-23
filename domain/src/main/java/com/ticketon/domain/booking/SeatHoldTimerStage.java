package com.ticketon.domain.booking;

import com.ticketon.domain.policy.TimePolicy;

/**
 * 선점 타이머가 지금 어느 단계의 시간을 세는지 — 타이머는 두 개다(docs/06 "타이머 두 개").
 * <table>
 *   <caption>타이머 두 개</caption>
 *   <tr><th>단계</th><th>시간</th><th>시작 시점</th></tr>
 *   <tr><td>좌석 선택 ~ 동의</td><td>10분</td><td>좌석(또는 매수) 선택 화면 진입</td></tr>
 *   <tr><td>결제</td><td>7분</td><td>결제창을 여는 순간 다시 시작</td></tr>
 * </table>
 * 회차 선택 단계에는 타이머가 없다 — 아직 아무것도 잠그지 않는다. 그래서 선점은 좌석(매수) 선택 화면에 들어가는 순간 생긴다.
 * <p>
 * 이 상수 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum SeatHoldTimerStage {

    /** 좌석(매수) 선택 · 쿠폰 입력 · 정보 확인 · 동의 — {@link TimePolicy#SEAT_SELECTION_TIMER}. 쿠폰 단계에서 다시 걸면 좌석을 붙잡는 시간만 길어진다. */
    SEAT_SELECTION,

    /** 결제창 안 — 앱 전환 · 카드 인증처럼 결제창 안에서 생기는 지연을 위한 {@link TimePolicy#PAYMENT_TIMER}. */
    PAYMENT
}
