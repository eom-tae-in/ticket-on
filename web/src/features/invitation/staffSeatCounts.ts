import type { SessionStaffSeats } from "@/shared/event/organizerEventApi";

export type StaffSeatCounts = {
  /** 관계자석 — 판매 제외한 좌석과 확보한 수 */
  staff: number;
  /** 그 가운데 아직 초대권을 걸지 않은 수 */
  remaining: number;
};

/** 회차마다의 관계자석을 더한다. 예매가 마감된 뒤 초대에 쓴 일반 좌석은 관계자석이 아니라 세지 않는다 */
export function countStaffSeats(sessions: readonly SessionStaffSeats[]): StaffSeatCounts {
  const counts = { staff: 0, remaining: 0 };
  for (const { excludedSeatIds, invitedSeatIds, quantityZones } of sessions) {
    const invited = new Set(invitedSeatIds);
    counts.staff += excludedSeatIds.length;
    counts.remaining += excludedSeatIds.filter((seatId) => !invited.has(seatId)).length;
    for (const { staffReservedCount, invitedCount } of quantityZones) {
      counts.staff += staffReservedCount;
      counts.remaining += Math.max(0, staffReservedCount - invitedCount);
    }
  }
  return counts;
}
