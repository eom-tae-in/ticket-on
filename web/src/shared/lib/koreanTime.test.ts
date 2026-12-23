import { describe, expect, it } from "vitest";
import { formatFullDate, formatMonthDay, formatMonthDayWeekday, formatTime } from "./koreanTime";

describe("한국 시각 표시", () => {
  it("서버가 준 일시를 보는 사람의 시간대와 상관없이 적힌 그대로 보인다", () => {
    const text = "2026-03-10T00:02:00+09:00";

    expect(formatMonthDay(text)).toBe("3/10");
    expect(formatMonthDayWeekday(text)).toBe("3/10 (화)");
    expect(formatTime(text)).toBe("00:02");
    expect(formatFullDate(text)).toBe("2026.3.10");
  });

  it("시각이 없는 날짜도 받는다", () => {
    expect(formatMonthDayWeekday("2026-03-13")).toBe("3/13 (금)");
  });
});
