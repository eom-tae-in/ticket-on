import { describe, expect, it } from "vitest";
import { minutesBetween, momentAfter } from "./performanceTime";

const STARTS_AT = "2026-03-15T23:30:00+09:00";

describe("공연한 시간", () => {
  it("시작보다 이른 시각은 자정을 넘긴 다음 날로 본다", () => {
    expect(momentAfter(STARTS_AT, "23:50")).toBe("2026-03-15T23:50:00+09:00");
    expect(momentAfter(STARTS_AT, "00:10")).toBe("2026-03-16T00:10:00+09:00");
    expect(momentAfter(STARTS_AT, "")).toBeUndefined();
  });

  it("두 때 사이의 분을 센다", () => {
    expect(minutesBetween(STARTS_AT, "2026-03-16T00:10:00+09:00")).toBe(40);
  });
});
