import { describe, expect, it } from "vitest";
import type { FloorPlan, Seat } from "./eventSetupApi";
import { commonValue, normalizeAngle, snap, withActivation, withBlockPosition, withZone } from "./seatEditorState";

const seat = (seatId: number, zoneId: number | null = null): Seat => ({ seatId, row: 1, number: seatId, zoneId, attribute: "GENERAL", active: true });

const PLAN: FloorPlan = {
  eventId: 7,
  zones: [],
  blocks: [
    { blockId: 1, name: "1층", rows: 1, columns: 2, position: { x: 0, y: 0 }, angleDegrees: 0, seats: [seat(1), seat(2, 7)] },
    { blockId: 2, name: "2층", rows: 1, columns: 1, position: { x: 0, y: 60 }, angleDegrees: 0, seats: [seat(3)] },
  ],
};

describe("seatEditorState", () => {
  it("고른 좌석만 구역이 바뀌고, 고른 좌석이 없는 블록은 그대로다", () => {
    const changed = withZone(PLAN, new Set([1]), 9);

    expect(changed.blocks[0].seats.map(({ zoneId }) => zoneId)).toEqual([9, 7]);
    expect(changed.blocks[1]).toBe(PLAN.blocks[1]);
  });

  it("자리를 지워도 번호와 구역은 남는다", () => {
    expect(withActivation(PLAN, new Set([2]), false).blocks[0].seats[1]).toEqual({ ...seat(2, 7), active: false });
  });

  it("블록 하나만 옮긴다", () => {
    expect(withBlockPosition(PLAN, 2, { x: 10, y: 80 }).blocks.map(({ position }) => position)).toEqual([
      { x: 0, y: 0 },
      { x: 10, y: 80 },
    ]);
  });

  it("값이 섞여 있으면 공통 값이 없다", () => {
    expect(commonValue(PLAN.blocks[0].seats, ({ zoneId }) => zoneId)).toBeUndefined();
    expect(commonValue([seat(1, 7), seat(2, 7)], ({ zoneId }) => zoneId)).toBe(7);
  });

  it("옮길 자리는 10 단위로, 각도는 0~359도로 맞춘다", () => {
    expect(snap({ x: 14, y: -26 })).toEqual({ x: 10, y: -30 });
    expect([normalizeAngle(-15), normalizeAngle(360)]).toEqual([345, 0]);
  });
});
