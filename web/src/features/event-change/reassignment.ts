import type { ReassignedGroup } from "@/shared/event/ReassignmentTable";
import type { ZoneSeats } from "./eventChangeApi";

/** 티켓 → 새 좌석 */
export type Seating = ReadonlyMap<number, number>;

/** 서버가 만든 안의 자리 */
export function proposedSeating(groups: readonly ReassignedGroup[]): Seating {
  return new Map(groups.flatMap(({ seats }) => seats.map(({ ticketId, newSeatId }) => [ticketId, newSeatId])));
}

/** 티켓을 그 자리로 옮긴다. 같은 회차의 다른 티켓이 앉아 있으면 자리를 맞바꾼다 */
export function moveTo(groups: readonly ReassignedGroup[], seating: Seating, ticketId: number, seatId: number): Seating {
  const sessionId = groups.find(({ seats }) => seats.some((seat) => seat.ticketId === ticketId))?.sessionId;
  const sameSession = groups.filter((group) => group.sessionId === sessionId).flatMap(({ seats }) => seats);
  const occupant = sameSession.find((seat) => seating.get(seat.ticketId) === seatId);
  const next = new Map(seating);
  const left = seating.get(ticketId);
  if (occupant && left !== undefined) {
    next.set(occupant.ticketId, left);
  }
  return next.set(ticketId, seatId);
}

/** 조정한 자리를 표에 보일 안으로 바꾼다 */
export function withSeating(groups: readonly ReassignedGroup[], seating: Seating, zones: readonly ZoneSeats[]): ReassignedGroup[] {
  const labels = new Map(zones.flatMap(({ seats }) => seats.map(({ seatId, label }) => [seatId, label])));
  return groups.map((group) => ({
    ...group,
    seats: group.seats.map((seat) => {
      const newSeatId = seating.get(seat.ticketId) ?? seat.newSeatId;
      return { ...seat, newSeatId, newSeat: labels.get(newSeatId) ?? seat.newSeat };
    }),
  }));
}
