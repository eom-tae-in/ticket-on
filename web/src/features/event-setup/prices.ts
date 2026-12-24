import { addDays, formatMonthDay, formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import type { BundleProduct, Discount, DiscountPeriod, PriceAdjustment, Pricing, SessionPrices } from "./eventSetupApi";

const PRICE_UNIT = 100;

/** 퍼센트를 적용한 가격은 100원 단위로 내린다. 올리면 관객이 손해를 본다(docs/05) */
function floorToUnit(amount: number): number {
  return Math.floor(amount / PRICE_UNIT) * PRICE_UNIT;
}

/** 조정한 회차 가격 미리보기. 저장하면 서버가 다시 계산한다 */
export function adjustedPrice(basePrice: number, { kind, amount, percent }: PriceAdjustment): number {
  switch (kind) {
    case "AMOUNT":
      return basePrice + (amount ?? 0);
    case "PERCENT":
      return floorToUnit((basePrice * (100 + (percent ?? 0))) / 100);
    default:
      return basePrice;
  }
}

/** −20%, +5,000원, 조정 없음 */
export function formatAdjustment({ kind, amount, percent }: PriceAdjustment): string {
  const value = kind === "AMOUNT" ? (amount ?? 0) : kind === "PERCENT" ? (percent ?? 0) : 0;
  if (value === 0) {
    return "조정 없음";
  }
  return `${value > 0 ? "+" : "−"}${formatNumber(Math.abs(value))}${kind === "AMOUNT" ? "원" : "%"}`;
}

/** 10%, 5,000원 */
export function formatDiscount({ method, value }: Discount): string {
  return method === "RATE" ? `${value}%` : formatWon(value);
}

/** 9/17 (목) 19:30. 종일형이면 날짜만 */
export function formatSession({ date, startTime }: Pick<SessionPrices, "date" | "startTime">): string {
  return [formatMonthDayWeekday(date), startTime?.slice(0, 5)].filter(Boolean).join(" ");
}

/** 할인 기간은 날짜로 고른다 — 시작일 0시부터 종료일이 끝날 때까지 */
export function toDiscountPeriod(firstDate: string, lastDate: string): DiscountPeriod {
  return { startsAt: firstDate && midnightOf(firstDate), endsAt: lastDate && midnightOf(addDays(lastDate, 1)) };
}

function midnightOf(date: string): string {
  return `${date}T00:00:00+09:00`;
}

export function firstDateOf({ startsAt }: DiscountPeriod): string {
  return startsAt.slice(0, 10);
}

/** 끝 순간은 들어가지 않으니 0시에 끝나면 그 전날이 마지막 날이다 */
export function lastDateOf({ endsAt }: DiscountPeriod): string {
  return endsAt.slice(11, 19) === "00:00:00" ? addDays(endsAt.slice(0, 10), -1) : endsAt.slice(0, 10);
}

/** 9/1 – 9/7 */
export function formatDiscountPeriod(period: DiscountPeriod): string {
  return `${formatMonthDay(firstDateOf(period))} – ${formatMonthDay(lastDateOf(period))}`;
}

/** 묶을 수 있는 날짜 — 날짜 순, 회차가 여럿이어도 하나 */
export function datesOf(sessions: readonly SessionPrices[]): { dateId: number; date: string }[] {
  return [...new Map(sessions.map(({ dateId, date }) => [dateId, { dateId, date }])).values()].sort((left, right) =>
    left.date.localeCompare(right.date),
  );
}

export function defaultBundleRate(defaults: Pricing["bundleDiscountDefaults"], dateCount: number): number {
  return defaults.filter((option) => option.dateCount <= dateCount).at(-1)?.discountRate ?? 0;
}

export type BundlePrice = { total: number; price: number };

/** 묶음권의 가장 싼 조합 — 한 구역에서 날짜마다 가장 싼 회차를 더하고 할인한다. 회차가 없는 날짜가 있으면 undefined */
export function cheapestBundle(
  sessions: readonly SessionPrices[],
  { dateIds, zoneIds, discountRate }: Pick<BundleProduct, "dateIds" | "zoneIds" | "discountRate">,
): BundlePrice | undefined {
  const totals = zoneIds.map((zoneId) =>
    dateIds.reduce((total, dateId) => {
      const prices = sessions
        .filter((session) => session.dateId === dateId)
        .flatMap(({ prices: ofZones }) => ofZones.filter((each) => each.zoneId === zoneId).map(({ price }) => price ?? Infinity));
      return total + Math.min(...prices);
    }, 0),
  );
  const total = Math.min(...totals);
  return dateIds.length > 0 && Number.isFinite(total) ? { total, price: floorToUnit((total * (100 - discountRate)) / 100) } : undefined;
}
