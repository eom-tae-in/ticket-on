import { describe, expect, it } from "vitest";
import type { SeatBlock } from "@/shared/event/organizerEventApi";
import { describeSeats, rowsOfZone } from "./describeSeats";

function block(blockId: number, name: string, rows: number, columns: number): SeatBlock {
  return {
    blockId,
    name,
    rows,
    columns,
    position: { x: 0, y: 0 },
    angleDegrees: 0,
    seats: Array.from({ length: rows * columns }, (_, index) => ({
      seatId: blockId * 1000 + index,
      row: Math.floor(index / columns) + 1,
      number: (index % columns) + 1,
      zoneId: Math.floor(index / columns) < 2 ? 31 : 32,
      attribute: "GENERAL",
      active: true,
    })),
  };
}

describe("고른 좌석의 자리", () => {
  it("이어진 번호를 묶고, 다 고른 열은 한마디로 줄인다", () => {
    const hall = block(1, "1층", 4, 5);

    expect(describeSeats([hall], new Set([1001, 1002, 1004]))).toBe("1열 2–3, 5번");
    expect(describeSeats([hall], new Set([...Array.from({ length: 10 }, (_, index) => 1000 + index), 1010]))).toBe("1–2열 전체, 3열 1번");
  });

  it("블록이 여럿이면 블록 이름을 붙인다", () => {
    expect(describeSeats([block(1, "1층", 2, 2), block(2, "2층", 2, 2)], new Set([1000, 2003]))).toBe("1층 1열 1번 · 2층 2열 2번");
  });

  it("구역이 걸친 열은 블록이 하나일 때만 말한다", () => {
    expect(rowsOfZone([block(1, "1층", 4, 5)], 31)).toBe("1–2열");
    expect(rowsOfZone([block(1, "1층", 4, 5), block(2, "2층", 4, 5)], 31)).toBeUndefined();
  });
});
