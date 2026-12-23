import type { BookingSettings } from "./eventSetupApi";

type Tier = BookingSettings["cancellationFeeTiers"][number];

/** 소비자분쟁해결기준의 구간과 공제율(docs/08 "법적 기준") */
export const STANDARD_TIERS: readonly (Tier & { label: string })[] = [
  { fromDaysBefore: 10, deductionRatePercent: 0, label: "관람일 10일 전까지" },
  { fromDaysBefore: 7, deductionRatePercent: 10, label: "9~7일 전" },
  { fromDaysBefore: 3, deductionRatePercent: 20, label: "6~3일 전" },
  { fromDaysBefore: 1, deductionRatePercent: 30, label: "2~1일 전" },
  { fromDaysBefore: 0, deductionRatePercent: 90, label: "당일 (시작 전)" },
];

/** 관람일 며칠 전에 취소하면 몇 %를 떼는지. 서버는 공제율이 같은 이웃 구간을 합쳐서 준다 */
export function rateAt(tiers: readonly Tier[], daysBefore: number): number {
  const applied = tiers
    .filter(({ fromDaysBefore }) => fromDaysBefore <= daysBefore)
    .reduce((latest, tier) => (tier.fromDaysBefore > latest.fromDaysBefore ? tier : latest));
  return applied.deductionRatePercent;
}

/** 관객에게 유리한 쪽으로만 바꿀 수 있어 기준 이하만 고르게 한다. 5% 단위 */
export function selectableRates(standardRate: number): number[] {
  return Array.from({ length: standardRate / 5 + 1 }, (_, index) => index * 5).reverse();
}

export function formatRate(rate: number): string {
  return rate === 0 ? "공제 없음" : `${rate}%`;
}
