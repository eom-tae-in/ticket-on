import type { SeatHold, ZoneChoice } from "./seatHoldApi";

export type TicketGroup = { key: string; zone: ZoneChoice; price: number; regularPrice: number; count: number };

/** 담긴 티켓을 구역과 가격이 같은 것끼리 묶는다. 한 구역에서도 조기예매를 받은 것과 정가가 섞일 수 있다 */
export function ticketGroupsOf(tickets: SeatHold["tickets"], zones: readonly ZoneChoice[]): TicketGroup[] {
  const groups = new Map<string, TicketGroup>();
  for (const { zoneId, price, regularPrice } of tickets) {
    const key = `${zoneId}-${price}`;
    const zone = zones.find((each) => each.zoneId === zoneId);
    const group = groups.get(key);
    if (group) {
      group.count += 1;
    } else if (zone) {
      groups.set(key, { key, zone, price, regularPrice, count: 1 });
    }
  }
  return [...groups.values()];
}
