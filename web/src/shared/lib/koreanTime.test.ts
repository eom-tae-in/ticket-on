import { describe, expect, it } from "vitest";
import { addDays, formatDotPeriod, formatFullDate, formatMonthDay, formatMonthDayWeekday, formatTime, koreanToday } from "./koreanTime";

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

  it("오늘은 한국 날짜다", () => {
    expect(koreanToday(new Date("2026-03-09T15:30:00Z"))).toBe("2026-03-10");
    expect(addDays("2026-02-28", 1)).toBe("2026-03-01");
  });

  it("기간은 첫날과 마지막 날을 잇고, 하루면 날짜 하나만 보인다", () => {
    expect(formatDotPeriod("2026-03-10", "2026-03-22")).toBe("3.10 – 3.22");
    expect(formatDotPeriod("2026-03-28", "2026-03-28")).toBe("3.28");
  });
});
