import { addDays } from "@/shared/lib/koreanTime";

const MINUTE = 60_000;

/** 회차가 시작하기로 한 때를 기준으로 시각(19:50)을 일시로 바꾼다. 시작보다 이른 시각은 자정을 넘긴 다음 날이다 */
export function momentAfter(startsAt: string, time: string): string | undefined {
  if (!/^\d{2}:\d{2}$/.test(time)) {
    return undefined;
  }
  const startDate = startsAt.slice(0, 10);
  const date = time < startsAt.slice(11, 16) ? addDays(startDate, 1) : startDate;
  return `${date}T${time}:00+09:00`;
}

/** 두 때 사이의 분 */
export function minutesBetween(from: string, to: string): number {
  return Math.round((Date.parse(to) - Date.parse(from)) / MINUTE);
}
