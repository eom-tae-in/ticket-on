import { describe, expect, it } from "vitest";
import { blockBounds, mapBounds, seatCenter, stagePosition } from "./geometry";
import { nearestSeat } from "./nearestSeat";
import { fit, keepInside, zoomAt } from "./viewport";

const block = (changes = {}) => ({ position: { x: 100, y: 200 }, angleDegrees: 0, rows: 2, columns: 4, ...changes });

describe("좌석 배치도의 좌표", () => {
  it("좌석은 블록의 왼쪽 위에서 한 칸에 20씩 놓인다", () => {
    expect(seatCenter(block(), 1, 1)).toEqual({ x: 110, y: 210 });
    expect(seatCenter(block(), 2, 4)).toEqual({ x: 170, y: 230 });
  });

  it("블록 한가운데를 축으로 시계 방향으로 돌린다", () => {
    const turned = block({ angleDegrees: 90 });

    // 맨 앞줄 왼쪽 끝이 오른쪽 위로 간다
    const seat = seatCenter(turned, 1, 1);
    expect(seat.x).toBeCloseTo(150);
    expect(seat.y).toBeCloseTo(190);
    const bounds = blockBounds(turned);
    expect([bounds.left, bounds.top, bounds.right, bounds.bottom].map(Math.round)).toEqual([120, 180, 160, 260]);
  });

  it("무대 자리가 없으면 블록들의 가운데 위에 둔다", () => {
    expect(stagePosition({ x: 1, y: 2 }, [block()])).toEqual({ x: 1, y: 2 });
    expect(stagePosition(null, [block()])).toEqual({ x: 46, y: 138 });
    expect(mapBounds(null, [block()])).toEqual({ left: 46, top: 138, right: 234, bottom: 240 });
  });
});

describe("배치도를 보는 창", () => {
  const content = { width: 400, height: 200 };
  const frame = { width: 200, height: 200 };

  it("전체가 보이게 맞추고 남는 쪽은 가운데에 둔다", () => {
    expect(fit(content, frame, 1)).toEqual({ scale: 0.5, x: 0, y: 50 });
    expect(fit({ width: 100, height: 100 }, frame, 1)).toEqual({ scale: 1, x: 50, y: 50 });
  });

  it("확대해도 붙잡은 점은 그 자리에 있다", () => {
    expect(zoomAt({ scale: 1, x: 0, y: 0 }, 2, { x: 50, y: 20 })).toEqual({ scale: 2, x: -50, y: -20 });
  });

  it("끝까지 끌어도 배치도가 창 밖으로 사라지지 않는다", () => {
    expect(keepInside({ scale: 1, x: 999, y: 0 }, content, frame)).toEqual({ scale: 1, x: 0, y: 0 });
    expect(keepInside({ scale: 1, x: -999, y: 0 }, content, frame)).toEqual({ scale: 1, x: -200, y: 0 });
  });
});

it("화살표 키는 같은 줄의 옆 좌석을 먼저 찾고, 그 방향에 좌석이 없으면 멈춘다", () => {
  const seats = [
    { id: "옆", center: { x: 40, y: 0 } },
    { id: "대각선", center: { x: 20, y: 20 } },
  ];

  expect(nearestSeat(seats, { x: 0, y: 0 }, "ArrowRight")?.id).toBe("옆");
  expect(nearestSeat(seats, { x: 0, y: 0 }, "ArrowLeft")).toBeUndefined();
});
