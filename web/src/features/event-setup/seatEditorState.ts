import type { FloorPlan, Point, Seat, SeatAttribute } from "./eventSetupApi";

/** 고른 좌석만 바꾼 배치도 */
function changeSeats(plan: FloorPlan, seatIds: ReadonlySet<number>, change: Partial<Seat>): FloorPlan {
  return {
    ...plan,
    blocks: plan.blocks.map((block) =>
      block.seats.some(({ seatId }) => seatIds.has(seatId))
        ? { ...block, seats: block.seats.map((seat) => (seatIds.has(seat.seatId) ? { ...seat, ...change } : seat)) }
        : block,
    ),
  };
}

export const withZone = (plan: FloorPlan, seatIds: ReadonlySet<number>, zoneId: number | null) => changeSeats(plan, seatIds, { zoneId });

export const withAttribute = (plan: FloorPlan, seatIds: ReadonlySet<number>, attribute: SeatAttribute) =>
  changeSeats(plan, seatIds, { attribute });

export const withActivation = (plan: FloorPlan, seatIds: ReadonlySet<number>, active: boolean) => changeSeats(plan, seatIds, { active });

export function withBlockPosition(plan: FloorPlan, blockId: number, position: Point): FloorPlan {
  return { ...plan, blocks: plan.blocks.map((block) => (block.blockId === blockId ? { ...block, position } : block)) };
}

export function withBlockAngle(plan: FloorPlan, blockId: number, angleDegrees: number): FloorPlan {
  return { ...plan, blocks: plan.blocks.map((block) => (block.blockId === blockId ? { ...block, angleDegrees } : block)) };
}

/** 고른 좌석이 모두 같은 값이면 그 값, 섞여 있으면 undefined */
export function commonValue<Value>(seats: readonly Seat[], valueOf: (seat: Seat) => Value): Value | undefined {
  const [first, ...rest] = seats.map(valueOf);
  return rest.every((value) => value === first) ? first : undefined;
}

/** 옮길 때 맞추는 간격 — 좌석 반 칸. 블록끼리 줄을 맞추기 쉽다 */
export const SNAP = 10;

export function snap({ x, y }: Point): Point {
  return { x: Math.round(x / SNAP) * SNAP, y: Math.round(y / SNAP) * SNAP };
}

/** -15 → 345 */
export function normalizeAngle(degrees: number): number {
  return ((Math.round(degrees) % 360) + 360) % 360;
}
