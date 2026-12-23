package com.ticketon.application.event.query;

/**
 * 행사 하나의 회차와 판매를 센 값 — 내 행사 목록의 "7회차"와 "판매 702 / 846". 취소된 회차는 세지 않는다.
 *
 * @param sessionCount  회차 수
 * @param sellableCount 관객에게 팔 수 있는 자리의 수 — 모든 회차를 더한다. 관계자석, 초대권으로 나간 자리, 꺼진 좌석은 뺀다
 * @param soldCount     판 자리의 수
 * @param invitedCount  초대권으로 나간 자리의 수
 */
public record EventSalesTally(int sessionCount, int sellableCount, int soldCount, int invitedCount) {
}
