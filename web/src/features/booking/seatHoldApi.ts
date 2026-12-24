import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { BookingTarget } from "./bookingTarget";

export type SeatHold = components["schemas"]["SeatHoldResponse"];
export type SeatSelection = components["schemas"]["SeatSelectionResponse"];
export type SeatChoice = components["schemas"]["SeatChoiceResponse"];
export type ZoneChoice = components["schemas"]["ZoneChoiceResponse"];

/** 선택을 시작한다. 같은 회차로 다시 부르면 고른 것과 남은 시간이 이어진다. 변경이면 가진 자리를 그대로 두고 새 자리를 잡는다 */
export function startSeatHold({ publicAddress, sessionIds, bundleProductId, change }: BookingTarget): Promise<SeatHold> {
  if (change) {
    return call(
      api.POST("/api/audience/bookings/{bookingId}/change", {
        params: { path: { bookingId: change.bookingId } },
        body: { ticketIds: change.ticketIds, sessionId: sessionIds[0] },
      }),
    );
  }
  return call(
    api.POST("/api/audience/events/{publicAddress}/seat-holds", { params: { path: { publicAddress } }, body: { sessionIds, bundleProductId } }),
  );
}

export function getSeatHold(holdId: number): Promise<SeatHold> {
  return call(api.GET("/api/audience/seat-holds/{holdId}", { params: { path: { holdId } } }));
}

export function getSeatSelection(holdId: number): Promise<SeatSelection> {
  return call(api.GET("/api/audience/seat-holds/{holdId}/seat-selection", { params: { path: { holdId } } }));
}

export function holdSeat(holdId: number, seatId: number): Promise<SeatHold> {
  return call(api.PUT("/api/audience/seat-holds/{holdId}/seats/{seatId}", { params: { path: { holdId, seatId } } }));
}

export function releaseSeat(holdId: number, seatId: number): Promise<SeatHold> {
  return call(api.DELETE("/api/audience/seat-holds/{holdId}/seats/{seatId}", { params: { path: { holdId, seatId } } }));
}

export function chooseQuantity(holdId: number, zoneId: number, count: number): Promise<SeatHold> {
  return call(api.PUT("/api/audience/seat-holds/{holdId}/quantity", { params: { path: { holdId } }, body: { zoneId, count } }));
}

/** [계속] — 조기예매가 마감된 티켓을 정가로 산다 */
export function confirmRegularPrice(holdId: number): Promise<SeatHold> {
  return call(api.POST("/api/audience/seat-holds/{holdId}/regular-price/confirm", { params: { path: { holdId } } }));
}

/** [좌석 취소] — 조기예매가 마감된 티켓만 놓는다 */
export function cancelRegularPrice(holdId: number): Promise<SeatHold> {
  return call(api.POST("/api/audience/seat-holds/{holdId}/regular-price/cancel", { params: { path: { holdId } } }));
}
