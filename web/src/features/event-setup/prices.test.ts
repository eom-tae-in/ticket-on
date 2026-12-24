import { describe, expect, it } from "vitest";
import type { SessionPrices } from "./eventSetupApi";
import {
  adjustedPrice,
  cheapestBundle,
  datesOf,
  defaultBundleRate,
  formatAdjustment,
  formatDiscountPeriod,
  toDiscountPeriod,
} from "./prices";
import { formatSession } from "@/shared/lib/sessionTime";

const session = (sessionId: number, dateId: number, date: string, price: number | null): SessionPrices => ({
  sessionId,
  dateId,
  date,
  startTime: null,
  priceAdjustment: { kind: "NONE" },
  prices: [{ zoneId: 1, price }],
});

describe("prices", () => {
  it("퍼센트 조정은 100원 단위로 내리고 금액 조정은 그대로 더한다", () => {
    expect(adjustedPrice(33_000, { kind: "PERCENT", percent: -15 })).toBe(28_000);
    expect(adjustedPrice(33_000, { kind: "AMOUNT", amount: 5_550 })).toBe(38_550);
    expect(adjustedPrice(33_000, { kind: "NONE" })).toBe(33_000);
  });

  it("조정을 부호와 함께 적는다", () => {
    expect(formatAdjustment({ kind: "PERCENT", percent: -20 })).toBe("−20%");
    expect(formatAdjustment({ kind: "AMOUNT", amount: 5_000 })).toBe("+5,000원");
    expect(formatAdjustment({ kind: "AMOUNT", amount: 0 })).toBe("조정 없음");
  });

  it("종일형 회차는 날짜만 적는다", () => {
    expect(formatSession({ date: "2026-09-17", startTime: "19:30:00" })).toBe("9/17 (목) 19:30");
    expect(formatSession({ date: "2026-09-17", startTime: null })).toBe("9/17 (목)");
  });

  it("할인 기간은 종료일이 끝날 때까지다", () => {
    const period = toDiscountPeriod("2026-09-01", "2026-09-30");

    expect(period).toEqual({ startsAt: "2026-09-01T00:00:00+09:00", endsAt: "2026-10-01T00:00:00+09:00" });
    expect(formatDiscountPeriod(period)).toBe("9/1 – 9/30");
  });

  it("묶음권은 날짜마다 가장 싼 회차를 더해 할인하고 100원 단위로 내린다", () => {
    const sessions = [
      session(1, 51, "2026-05-03", 40_000),
      session(2, 52, "2026-05-04", 50_000),
      session(3, 52, "2026-05-04", 60_000),
      session(4, 53, "2026-05-05", 50_000),
    ];

    expect(cheapestBundle(sessions, { dateIds: [51, 52, 53], zoneIds: [1], discountRate: 7 })).toEqual({ total: 140_000, price: 130_200 });
    expect(datesOf(sessions).map(({ dateId }) => dateId)).toEqual([51, 52, 53]);
  });

  it("묶은 날짜에 회차가 없거나 고른 구역이 없으면 묶음권 가격이 없다", () => {
    const sessions = [session(1, 51, "2026-05-03", 40_000)];

    expect(cheapestBundle(sessions, { dateIds: [51, 99], zoneIds: [1], discountRate: 3 })).toBeUndefined();
    expect(cheapestBundle(sessions, { dateIds: [51], zoneIds: [], discountRate: 3 })).toBeUndefined();
  });

  it("묶음권 할인율 기본값은 날짜 수를 따르고 마지막 값은 그 이상에도 쓴다", () => {
    const defaults = [
      { dateCount: 2, discountRate: 3 },
      { dateCount: 3, discountRate: 7 },
      { dateCount: 4, discountRate: 10 },
    ];

    expect([1, 2, 3, 6].map((dateCount) => defaultBundleRate(defaults, dateCount))).toEqual([0, 3, 7, 10]);
  });
});
