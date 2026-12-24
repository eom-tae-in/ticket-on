import { describe, expect, it } from "vitest";
import { summarizeSeatLabels } from "./seatLabels";

describe("좌석 여러 개의 표기", () => {
  it("이어진 번호는 묶고 끊긴 번호와 다른 열은 나눈다", () => {
    expect(summarizeSeatLabels(["4열 6번", "4열 5번"])).toBe("4열 5–6번");
    expect(summarizeSeatLabels(["1층 4열 5번", "1층 4열 7번", "1층 5열 1번"])).toBe("1층 4열 5번, 7번 · 1층 5열 1번");
    expect(summarizeSeatLabels(["특별석"])).toBe("특별석");
  });
});
