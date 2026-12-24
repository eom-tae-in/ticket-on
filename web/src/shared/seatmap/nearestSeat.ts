import type { Point } from "./geometry";

export type Direction = "ArrowUp" | "ArrowDown" | "ArrowLeft" | "ArrowRight";

const UNIT: Record<Direction, Point> = {
  ArrowUp: { x: 0, y: -1 },
  ArrowDown: { x: 0, y: 1 },
  ArrowLeft: { x: -1, y: 0 },
  ArrowRight: { x: 1, y: 0 },
};

/** 옆으로 벗어난 거리는 이만큼 더 멀게 친다. 같은 줄의 좌석이 먼저 골라진다 */
const SIDEWAYS_WEIGHT = 3;

/** 화살표 키로 옮길 좌석 — 그 방향에서 가장 가까운 것. 없으면 undefined */
export function nearestSeat<Seat extends { center: Point }>(seats: readonly Seat[], from: Point, direction: Direction): Seat | undefined {
  const unit = UNIT[direction];
  let nearest: Seat | undefined;
  let nearestDistance = Infinity;
  for (const seat of seats) {
    const [dx, dy] = [seat.center.x - from.x, seat.center.y - from.y];
    const forward = dx * unit.x + dy * unit.y;
    const sideways = Math.abs(dx * unit.y - dy * unit.x);
    const distance = forward + sideways * SIDEWAYS_WEIGHT;
    // 옆이 더 멀면 그 방향의 좌석이 아니다
    if (forward > 1 && sideways <= forward && distance < nearestDistance) {
      nearest = seat;
      nearestDistance = distance;
    }
  }
  return nearest;
}
