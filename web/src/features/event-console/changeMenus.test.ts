import { describe, expect, it } from "vitest";
import { eventChangeItems, sessionChangeItems } from "./changeMenus";
import type { SessionSales } from "./eventConsoleApi";

const EVENT = { organizerId: 12, eventId: 7 };
const SESSION = { sessionId: 30, date: "2026-03-15", startTime: "19:30", state: "ON_SALE" } as SessionSales;
const BEFORE = new Date("2026-03-15T19:29:00+09:00");
const AFTER = new Date("2026-03-15T19:30:00+09:00");
const labels = (items: { label: string }[]) => items.map(({ label }) => label);

describe("변경 메뉴", () => {
  it("시작하기 전에는 알리거나 옮기고, 시작한 뒤에는 지연과 중단을 처리한다", () => {
    expect(labels(sessionChangeItems(EVENT, SESSION, true, BEFORE))).toEqual(["출연자 변경 알림", "연기 신청", "회차 취소"]);
    expect(labels(sessionChangeItems(EVENT, SESSION, true, AFTER))).toEqual(["공연 지연 처리", "공연 중단 처리"]);
    expect(sessionChangeItems(EVENT, { ...SESSION, state: "CANCELLED" }, true, BEFORE)).toEqual([]);
  });

  it("종일형은 그날 하루 모두 보인다", () => {
    expect(sessionChangeItems(EVENT, { ...SESSION, startTime: undefined }, true, BEFORE)).toHaveLength(5);
  });

  it("배상이 걸린 일은 운영자에게 보이지 않는다", () => {
    expect(labels(sessionChangeItems(EVENT, SESSION, false, BEFORE))).toEqual(["연기 신청"]);
    expect(sessionChangeItems(EVENT, SESSION, false, AFTER)).toEqual([]);
    expect(labels(eventChangeItems(EVENT, "ON_SALE", false))).toEqual(["장소 변경 신청"]);
    expect(labels(eventChangeItems(EVENT, "ON_SALE", true))).toEqual(["장소 변경 신청", "행사 취소"]);
    expect(eventChangeItems(EVENT, "ENDED", true)).toEqual([]);
  });
});
