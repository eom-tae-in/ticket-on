import { describe, expect, it } from "vitest";
import { daysBetween, WEEKDAYS } from "./scheduleDays";

describe("여러 날 고르기", () => {
  it("고른 요일만 담는다", () => {
    expect(daysBetween("2026-09-17", "2026-09-27", ["토", "일"])).toEqual(["2026-09-19", "2026-09-20", "2026-09-26", "2026-09-27"]);
  });

  it("끝나는 날이 비었으면 하루다", () => {
    expect(daysBetween("2026-09-17", "", WEEKDAYS)).toEqual(["2026-09-17"]);
  });

  it("끝나는 날이 앞이거나 시작하는 날이 비었으면 없다", () => {
    expect(daysBetween("2026-09-17", "2026-09-16", WEEKDAYS)).toEqual([]);
    expect(daysBetween("", "2026-09-16", WEEKDAYS)).toEqual([]);
  });
});
