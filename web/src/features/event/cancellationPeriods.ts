import type { PublicEvent } from "@/shared/event/loadEvent";

type Tier = PublicEvent["cancellationFeeTiers"][number];

/**
 * 취소 공제 구간을 읽는 글로 바꾼다. 구간은 다음(더 먼) 구간이 시작하기 전날까지 이어진다.
 * 먼 날부터 "관람일 10일 전까지", "9~7일 전", …, "당일 (시작 전)"
 */
export function cancellationPeriods(tiers: readonly Tier[]): { period: string; deductionRate: number }[] {
  const farthestFirst = [...tiers].sort((a, b) => b.fromDaysBefore - a.fromDaysBefore);
  return farthestFirst.map(({ fromDaysBefore: until, deductionRate }, index) => {
    const from = index === 0 ? undefined : farthestFirst[index - 1].fromDaysBefore - 1;
    return { period: periodOf(from, until), deductionRate };
  });
}

function periodOf(from: number | undefined, until: number): string {
  if (from === undefined) {
    return until === 0 ? "관람 시작 전까지" : `관람일 ${until}일 전까지`;
  }
  if (until === 0) {
    return from === 0 ? "당일 (시작 전)" : `${from}일 전 ~ 당일 (시작 전)`;
  }
  return from === until ? `${until}일 전` : `${from}~${until}일 전`;
}
